import { useEffect, useMemo, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';
import { Modal } from '../../components/Modal';
import { QuestionBody } from '../../components/QuestionBody';
import { fileToDataUrl } from '../../utils/image';

const OPTIONS = ['A', 'B', 'C', 'D'];
const EMPTY_FORM = {
  questionText: '', questionImage: '', questionTable: '',
  optionA: '', optionB: '', optionC: '', optionD: '',
  correctOption: 'A', explanation: '', marks: 1,
};

/** Small grid editor for a question's data table (stored as a JSON array of rows). */
function TableEditor({ value, onChange }) {
  let rows = [];
  try { rows = value ? JSON.parse(value) : []; } catch { rows = []; }
  const emit = (r) => onChange(r.length ? JSON.stringify(r) : '');
  const setCell = (i, j, v) => emit(rows.map((row, a) => (a === i ? row.map((c, b) => (b === j ? v : c)) : row)));
  const cols = rows[0]?.length || 0;

  if (!rows.length) {
    return <div><button type="button" className="secondary" onClick={() => emit([['', ''], ['', '']])}>▦ Add a table</button></div>;
  }
  return (
    <div>
      <div className="table-wrap" style={{ padding: 8 }}>
        <table className="table-editor">
          <tbody>
            {rows.map((row, i) => (
              <tr key={i}>
                {row.map((cell, j) => (
                  <td key={j}><input value={cell} onChange={(e) => setCell(i, j, e.target.value)} /></td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="attach-row">
        <button type="button" className="secondary" onClick={() => emit([...rows, Array(cols).fill('')])}>+ Row</button>
        <button type="button" className="secondary" onClick={() => emit(rows.map((r) => [...r, '']))}>+ Column</button>
        <button type="button" className="secondary" disabled={rows.length < 2} onClick={() => emit(rows.slice(0, -1))}>− Row</button>
        <button type="button" className="secondary" disabled={cols < 2} onClick={() => emit(rows.map((r) => r.slice(0, -1)))}>− Column</button>
        <button type="button" className="link-button danger" onClick={() => emit([])}>Remove table</button>
      </div>
    </div>
  );
}

export default function PaperQuestions() {
  const { id } = useParams();
  const navigate = useNavigate();

  const [paper, setPaper] = useState(null);
  const [questions, setQuestions] = useState([]);
  const [error, setError] = useState('');
  const [info, setInfo] = useState('');

  // Import flow state
  const [parsedQuestions, setParsedQuestions] = useState(null); // parsed from docx/pdf, no answers yet
  const [answerKeyByOrder, setAnswerKeyByOrder] = useState({}); // orderIndex -> {correctOption, marks, explanation}
  const [importing, setImporting] = useState(false);
  const [parsing, setParsing] = useState(false);
  const [replacePrompt, setReplacePrompt] = useState(''); // set when the paper already has student attempts

  // Add / edit form state
  const [form, setForm] = useState(EMPTY_FORM);
  const [editingId, setEditingId] = useState(null);
  const [showForm, setShowForm] = useState(false);
  const [toDelete, setToDelete] = useState(null);

  function reload() {
    api.get(`/teacher/papers/${id}`).then(setPaper).catch((e) => setError(e.message));
    api.get(`/teacher/papers/${id}/questions`).then(setQuestions).catch((e) => setError(e.message));
  }

  useEffect(reload, [id]);

  const preview = useMemo(() => {
    if (!parsedQuestions) return null;
    return parsedQuestions.map((q) => {
      const key = answerKeyByOrder[q.orderIndex];
      return {
        ...q,
        correctOption: key?.correctOption || '',
        marks: key?.marks ?? 1,
        explanation: key?.explanation || '',
      };
    });
  }, [parsedQuestions, answerKeyByOrder]);

  async function handlePaperUpload(e) {
    const file = e.target.files[0];
    if (!file) return;
    setError(''); setInfo('');
    const isPdf = file.name.toLowerCase().endsWith('.pdf');
    const fd = new FormData();
    fd.append('file', file);
    setParsing(true);
    try {
      const parsed = await api.postForm(`/teacher/papers/${id}/questions/${isPdf ? 'parse-pdf' : 'parse-docx'}`, fd);
      setParsedQuestions(parsed);
      const incompleteCount = parsed.filter((p) => !p.complete).length;
      const figures = parsed.filter((p) => p.questionImage || p.questionTable).length;
      setInfo(`Parsed ${parsed.length} questions` + (figures ? `, ${figures} with a figure/table` : '')
        + (incompleteCount ? ` (${incompleteCount} look incomplete - check them below)` : '.'));
    } catch (err) {
      setError(err.message);
    } finally {
      setParsing(false);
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

  function removePreviewFigure(orderIndex) {
    setParsedQuestions((qs) => qs.map((q) => (q.orderIndex === orderIndex ? { ...q, questionImage: null, questionTable: null } : q)));
  }

  async function confirmImport(discardAttempts = false) {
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
        questionImage: r.questionImage || null,
        questionTable: r.questionTable || null,
        optionA: r.optionA, optionB: r.optionB, optionC: r.optionC, optionD: r.optionD,
        correctOption: r.correctOption,
        explanation: r.explanation || null,
        marks: Number(r.marks) || 1,
      }));
      await api.post(`/teacher/papers/${id}/questions/import${discardAttempts ? '?discardAttempts=true' : ''}`, rows);
      setReplacePrompt('');
      setParsedQuestions(null);
      setAnswerKeyByOrder({});
      setInfo(`Imported ${rows.length} questions.`);
      reload();
    } catch (err) {
      if (err.status === 409) setReplacePrompt(err.message);
      else setError(err.message);
    } finally {
      setImporting(false);
    }
  }

  function openAdd() {
    setEditingId(null);
    setForm(EMPTY_FORM);
    setShowForm(true);
  }

  function openEdit(q) {
    setEditingId(q.id);
    setForm({
      questionText: q.questionText, questionImage: q.questionImage || '', questionTable: q.questionTable || '',
      optionA: q.optionA, optionB: q.optionB, optionC: q.optionC, optionD: q.optionD,
      correctOption: q.correctOption, explanation: q.explanation || '', marks: q.marks,
    });
    setShowForm(true);
    window.scrollTo({ top: document.body.scrollHeight, behavior: 'smooth' });
  }

  async function handleImagePick(e) {
    const file = e.target.files[0];
    if (!file) return;
    try {
      const dataUrl = await fileToDataUrl(file);
      setForm((f) => ({ ...f, questionImage: dataUrl }));
    } catch (err) {
      setError(err.message);
    }
    e.target.value = '';
  }

  async function saveForm(e) {
    e.preventDefault();
    setError('');
    const body = { ...form, marks: Number(form.marks) || 1 };
    try {
      if (editingId) await api.put(`/teacher/papers/${id}/questions/${editingId}`, body);
      else await api.post(`/teacher/papers/${id}/questions`, body);
      setForm(EMPTY_FORM);
      setEditingId(null);
      setShowForm(false);
      reload();
    } catch (err) {
      setError(err.message);
    }
  }

  async function deleteQuestion(qid) {
    try {
      await api.del(`/teacher/papers/${id}/questions/${qid}`);
      setToDelete(null);
      reload();
    } catch (err) {
      setError(err.message);
    }
  }

  const setF = (field) => (e) => setForm((f) => ({ ...f, [field]: e.target.value }));

  if (!paper) return <Loading />;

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
          Upload the paper as a <b>.pdf</b> or .docx. Questions and options are read automatically, and any
          figure, screenshot or table between a question and its options is kept as a picture. Then upload the
          answer key as a <b>.pdf</b> (answers and explanations are read from it) or a .csv (columns: QuestionNumber,
          CorrectAnswer, Marks, Explanation - CorrectAnswer can be A-D or 1-4), review the result below and confirm.
        </p>
        <div className="form-row">
          <div>
            <label>1. Paper (.pdf or .docx)</label>
            <input type="file" accept=".pdf,.docx" onChange={handlePaperUpload} disabled={parsing} />
            {parsing && <p className="text-muted" style={{ marginTop: 6 }}>Reading the paper…</p>}
          </div>
          <div>
            <label>2. Answer key (.pdf or .csv)</label>
            <input type="file" accept=".pdf,.csv" onChange={handleAnswerKeyUpload} disabled={!parsedQuestions} />
          </div>
        </div>

        {preview && (
          <>
            <div className="table-wrap" style={{ marginTop: 18 }}>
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
                      <td className="q-cell">
                        <div className="qbody-thumb">
                          <QuestionBody text={r.questionText} image={r.questionImage} table={r.questionTable} />
                        </div>
                        {(r.questionImage || r.questionTable) && (
                          <button type="button" className="link-button danger" onClick={() => removePreviewFigure(r.orderIndex)}>
                            Remove figure/table
                          </button>
                        )}
                      </td>
                      <td>{r.optionA}</td><td>{r.optionB}</td><td>{r.optionC}</td><td>{r.optionD}</td>
                      <td>
                        <select value={r.correctOption} onChange={(e) => updatePreviewRow(r.orderIndex, 'correctOption', e.target.value)}>
                          <option value="">—</option>
                          {OPTIONS.map((o) => <option key={o} value={o}>{o}</option>)}
                        </select>
                      </td>
                      <td>
                        <input type="number" min={1} style={{ width: 64 }} value={r.marks}
                               onChange={(e) => updatePreviewRow(r.orderIndex, 'marks', e.target.value)} />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="form-actions">
              <button type="button" className="secondary" onClick={() => { setParsedQuestions(null); setAnswerKeyByOrder({}); }}>
                Discard
              </button>
              <button type="button" onClick={() => confirmImport(false)} disabled={importing}>
                {importing ? 'Importing…' : `Confirm Import (${preview.length} questions)`}
              </button>
            </div>
          </>
        )}
      </section>

      <section className="card">
        <div className="page-header">
          <h3 style={{ margin: 0 }}>Questions ({questions.length})</h3>
          <button className="secondary" onClick={() => (showForm ? setShowForm(false) : openAdd())}>
            {showForm ? 'Cancel' : '+ Add one manually'}
          </button>
        </div>

        {showForm && (
          <form onSubmit={saveForm} className="card-form" style={{ marginBottom: 20 }}>
            <h3>{editingId ? 'Edit question' : 'New question'}</h3>
            <label>Question</label>
            <textarea rows={3} value={form.questionText} onChange={setF('questionText')} required />

            <label>Figure / screenshot (optional)</label>
            <div className="attach-row">
              {form.questionImage && <img src={form.questionImage} alt="Attached figure" />}
              <input type="file" accept="image/*" onChange={handleImagePick} style={{ width: 'auto' }} />
              {form.questionImage && (
                <button type="button" className="link-button danger" onClick={() => setForm((f) => ({ ...f, questionImage: '' }))}>
                  Remove
                </button>
              )}
            </div>

            <label>Table (optional)</label>
            <TableEditor value={form.questionTable} onChange={(v) => setForm((f) => ({ ...f, questionTable: v }))} />

            <div className="form-row">
              <div><label>Option A</label><input value={form.optionA} onChange={setF('optionA')} required /></div>
              <div><label>Option B</label><input value={form.optionB} onChange={setF('optionB')} required /></div>
            </div>
            <div className="form-row">
              <div><label>Option C</label><input value={form.optionC} onChange={setF('optionC')} required /></div>
              <div><label>Option D</label><input value={form.optionD} onChange={setF('optionD')} required /></div>
            </div>
            <div className="form-row">
              <div>
                <label>Correct Answer</label>
                <select value={form.correctOption} onChange={setF('correctOption')}>
                  {OPTIONS.map((o) => <option key={o} value={o}>{o}</option>)}
                </select>
              </div>
              <div><label>Marks</label><input type="number" min={1} value={form.marks} onChange={setF('marks')} /></div>
            </div>
            <label>Explanation (optional)</label>
            <textarea rows={2} value={form.explanation} onChange={setF('explanation')} />
            <div className="form-actions">
              <button type="button" className="secondary" onClick={() => setShowForm(false)}>Cancel</button>
              <button type="submit">{editingId ? 'Save changes' : 'Add Question'}</button>
            </div>
          </form>
        )}

        {questions.length === 0 ? (
          <p className="text-muted">No questions saved yet.</p>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead><tr><th>#</th><th>Question</th><th>Correct</th><th>Marks</th><th></th></tr></thead>
              <tbody>
                {questions.map((q) => (
                  <tr key={q.id}>
                    <td>{q.orderIndex}</td>
                    <td className="q-cell"><QuestionBody compact text={q.questionText} image={q.questionImage} table={q.questionTable} /></td>
                    <td>{q.correctOption}</td>
                    <td>{q.marks}</td>
                    <td className="row-actions">
                      <button className="link-button" onClick={() => openEdit(q)}>Edit</button>
                      <button className="link-button danger" onClick={() => setToDelete(q)}>Delete</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {replacePrompt && (
        <Modal icon="⚠️" title="Replace questions?" confirmLabel="Delete attempts and import" danger busy={importing}
               onConfirm={() => confirmImport(true)} onCancel={() => setReplacePrompt('')}>
          {replacePrompt}
        </Modal>
      )}

      {toDelete && (
        <Modal icon="🗑️" title={`Delete question ${toDelete.orderIndex}?`} confirmLabel="Delete" danger
               onConfirm={() => deleteQuestion(toDelete.id)} onCancel={() => setToDelete(null)}>
          The remaining questions will be renumbered.
        </Modal>
      )}
    </div>
  );
}
