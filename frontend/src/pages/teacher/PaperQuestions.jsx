import { useEffect, useMemo, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api } from '../../api/client';

const OPTIONS = ['A', 'B', 'C', 'D'];
const EMPTY_MANUAL = { questionText: '', optionA: '', optionB: '', optionC: '', optionD: '', correctOption: 'A', explanation: '', marks: 1 };

export default function PaperQuestions() {
  const { id } = useParams();
  const navigate = useNavigate();

  const [paper, setPaper] = useState(null);
  const [questions, setQuestions] = useState([]);
  const [error, setError] = useState('');
  const [info, setInfo] = useState('');

  // Import flow state
  const [docxQuestions, setDocxQuestions] = useState(null); // parsed, no answers yet
  const [answerKeyByOrder, setAnswerKeyByOrder] = useState({}); // orderIndex -> {correctOption, marks, explanation}
  const [importing, setImporting] = useState(false);

  // Manual add state
  const [manual, setManual] = useState(EMPTY_MANUAL);
  const [showManual, setShowManual] = useState(false);

  function reload() {
    api.get(`/teacher/papers/${id}`).then(setPaper).catch((e) => setError(e.message));
    api.get(`/teacher/papers/${id}/questions`).then(setQuestions).catch((e) => setError(e.message));
  }

  useEffect(reload, [id]);

  const preview = useMemo(() => {
    if (!docxQuestions) return null;
    return docxQuestions.map((q) => {
      const key = answerKeyByOrder[q.orderIndex];
      return {
        orderIndex: q.orderIndex,
        questionText: q.questionText,
        optionA: q.optionA, optionB: q.optionB, optionC: q.optionC, optionD: q.optionD,
        complete: q.complete,
        correctOption: key?.correctOption || '',
        marks: key?.marks ?? 1,
        explanation: key?.explanation || '',
      };
    });
  }, [docxQuestions, answerKeyByOrder]);

  async function handleDocxUpload(e) {
    const file = e.target.files[0];
    if (!file) return;
    setError(''); setInfo('');
    const fd = new FormData();
    fd.append('file', file);
    try {
      const parsed = await api.postForm(`/teacher/papers/${id}/questions/parse-docx`, fd);
      setDocxQuestions(parsed);
      const incompleteCount = parsed.filter((p) => !p.complete).length;
      setInfo(`Parsed ${parsed.length} questions from the document` + (incompleteCount ? ` (${incompleteCount} look incomplete - check them below)` : '.'));
    } catch (err) {
      setError(err.message);
    }
    e.target.value = '';
  }

  async function handleAnswerKeyUpload(e) {
    const file = e.target.files[0];
    if (!file) return;
    setError(''); setInfo('');
    const fd = new FormData();
    fd.append('file', file);
    try {
      const rows = await api.postForm(`/teacher/papers/${id}/questions/parse-answer-key`, fd);
      const byOrder = Object.fromEntries(rows.map((r) => [r.orderIndex, r]));
      setAnswerKeyByOrder(byOrder);
      setInfo(`Matched answers for ${rows.length} questions.`);
    } catch (err) {
      setError(err.message);
    }
    e.target.value = '';
  }

  function updatePreviewRow(orderIndex, field, value) {
    setAnswerKeyByOrder((prev) => ({
      ...prev,
      [orderIndex]: { ...prev[orderIndex], [field]: value },
    }));
  }

  async function confirmImport() {
    setError('');
    if (!preview) return;
    const missing = preview.filter((r) => !OPTIONS.includes(r.correctOption) || !r.complete);
    if (missing.length > 0) {
      setError(`${missing.length} question(s) are missing options or a correct answer - fix them before importing.`);
      return;
    }
    setImporting(true);
    try {
      const rows = preview.map((r) => ({
        orderIndex: r.orderIndex,
        questionText: r.questionText,
        optionA: r.optionA, optionB: r.optionB, optionC: r.optionC, optionD: r.optionD,
        correctOption: r.correctOption,
        explanation: r.explanation || null,
        marks: Number(r.marks) || 1,
      }));
      await api.post(`/teacher/papers/${id}/questions/import`, rows);
      setDocxQuestions(null);
      setAnswerKeyByOrder({});
      setInfo(`Imported ${rows.length} questions.`);
      reload();
    } catch (err) {
      setError(err.message);
    } finally {
      setImporting(false);
    }
  }

  async function addManual(e) {
    e.preventDefault();
    setError('');
    try {
      await api.post(`/teacher/papers/${id}/questions`, {
        ...manual,
        marks: Number(manual.marks) || 1,
      });
      setManual(EMPTY_MANUAL);
      setShowManual(false);
      reload();
    } catch (err) {
      setError(err.message);
    }
  }

  async function deleteQuestion(qid) {
    if (!confirm('Delete this question?')) return;
    try {
      await api.del(`/teacher/papers/${id}/questions/${qid}`);
      reload();
    } catch (err) {
      setError(err.message);
    }
  }

  if (!paper) return <p>Loading…</p>;

  return (
    <div>
      <div className="page-header">
        <div>
          <button className="link-button" onClick={() => navigate('/teacher')}>&larr; Back to papers</button>
          <h2>{paper.title}</h2>
          <p className="text-muted">{questions.length} question(s) currently saved · {paper.status}</p>
        </div>
      </div>

      {error && <div className="auth-error">{error}</div>}
      {info && <div className="auth-info">{info}</div>}

      <section className="card">
        <h3>Import from files</h3>
        <p className="text-muted">
          Upload the paper as a .docx (questions + options are read automatically), then upload a
          separate answer-key CSV (columns: QuestionNumber, CorrectAnswer, Marks, Explanation - CorrectAnswer
          can be A-D or 1-4). Review the merged result below, then confirm.
        </p>
        <div className="form-row">
          <div>
            <label>1. Paper (.docx)</label>
            <input type="file" accept=".docx" onChange={handleDocxUpload} />
          </div>
          <div>
            <label>2. Answer key (.csv)</label>
            <input type="file" accept=".csv" onChange={handleAnswerKeyUpload} disabled={!docxQuestions} />
          </div>
        </div>

        {preview && (
          <>
            <table className="data-table preview-table">
              <thead>
                <tr>
                  <th>#</th><th>Question</th><th>A</th><th>B</th><th>C</th><th>D</th>
                  <th>Correct</th><th>Marks</th>
                </tr>
              </thead>
              <tbody>
                {preview.map((r) => (
                  <tr key={r.orderIndex} className={!r.complete || !r.correctOption ? 'row-warning' : ''}>
                    <td>{r.orderIndex}</td>
                    <td className="q-cell">{r.questionText}</td>
                    <td>{r.optionA}</td><td>{r.optionB}</td><td>{r.optionC}</td><td>{r.optionD}</td>
                    <td>
                      <select value={r.correctOption} onChange={(e) => updatePreviewRow(r.orderIndex, 'correctOption', e.target.value)}>
                        <option value="">—</option>
                        {OPTIONS.map((o) => <option key={o} value={o}>{o}</option>)}
                      </select>
                    </td>
                    <td>
                      <input type="number" min={1} style={{ width: 56 }} value={r.marks}
                             onChange={(e) => updatePreviewRow(r.orderIndex, 'marks', e.target.value)} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            <div className="form-actions">
              <button type="button" className="secondary" onClick={() => { setDocxQuestions(null); setAnswerKeyByOrder({}); }}>
                Discard
              </button>
              <button type="button" onClick={confirmImport} disabled={importing}>
                {importing ? 'Importing…' : `Confirm Import (${preview.length} questions)`}
              </button>
            </div>
          </>
        )}
      </section>

      <section className="card">
        <div className="page-header">
          <h3>Questions ({questions.length})</h3>
          <button className="secondary" onClick={() => setShowManual((s) => !s)}>
            {showManual ? 'Cancel' : '+ Add one manually'}
          </button>
        </div>

        {showManual && (
          <form onSubmit={addManual} className="card-form">
            <label>Question</label>
            <textarea rows={2} value={manual.questionText} onChange={(e) => setManual((m) => ({ ...m, questionText: e.target.value }))} required />
            <div className="form-row">
              <div><label>Option A</label><input value={manual.optionA} onChange={(e) => setManual((m) => ({ ...m, optionA: e.target.value }))} required /></div>
              <div><label>Option B</label><input value={manual.optionB} onChange={(e) => setManual((m) => ({ ...m, optionB: e.target.value }))} required /></div>
            </div>
            <div className="form-row">
              <div><label>Option C</label><input value={manual.optionC} onChange={(e) => setManual((m) => ({ ...m, optionC: e.target.value }))} required /></div>
              <div><label>Option D</label><input value={manual.optionD} onChange={(e) => setManual((m) => ({ ...m, optionD: e.target.value }))} required /></div>
            </div>
            <div className="form-row">
              <div>
                <label>Correct Answer</label>
                <select value={manual.correctOption} onChange={(e) => setManual((m) => ({ ...m, correctOption: e.target.value }))}>
                  {OPTIONS.map((o) => <option key={o} value={o}>{o}</option>)}
                </select>
              </div>
              <div><label>Marks</label><input type="number" min={1} value={manual.marks} onChange={(e) => setManual((m) => ({ ...m, marks: e.target.value }))} /></div>
            </div>
            <label>Explanation (optional)</label>
            <textarea rows={2} value={manual.explanation} onChange={(e) => setManual((m) => ({ ...m, explanation: e.target.value }))} />
            <div className="form-actions">
              <button type="submit">Add Question</button>
            </div>
          </form>
        )}

        {questions.length === 0 ? (
          <p className="text-muted">No questions saved yet.</p>
        ) : (
          <table className="data-table">
            <thead><tr><th>#</th><th>Question</th><th>Correct</th><th>Marks</th><th></th></tr></thead>
            <tbody>
              {questions.map((q) => (
                <tr key={q.id}>
                  <td>{q.orderIndex}</td>
                  <td className="q-cell">{q.questionText}</td>
                  <td>{q.correctOption}</td>
                  <td>{q.marks}</td>
                  <td><button className="link-button danger" onClick={() => deleteQuestion(q.id)}>Delete</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
    </div>
  );
}
