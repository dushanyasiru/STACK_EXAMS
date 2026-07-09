import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api } from '../../api/client';

const EMPTY = {
  title: '',
  description: '',
  grade: 10,
  subject: 'ICT',
  unit: '',
  durationMinutes: 60,
  passingMarkPercent: 40,
  showExplanations: true,
};

export default function PaperForm() {
  const { id } = useParams();
  const isEdit = Boolean(id);
  const navigate = useNavigate();
  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (isEdit) {
      api.get(`/teacher/papers/${id}`).then((p) => setForm({
        title: p.title, description: p.description || '', grade: p.grade, subject: p.subject,
        unit: p.unit || '', durationMinutes: p.durationMinutes, passingMarkPercent: p.passingMarkPercent,
        showExplanations: p.showExplanations,
      })).catch((e) => setError(e.message));
    }
  }, [id, isEdit]);

  function set(field, value) {
    setForm((f) => ({ ...f, [field]: value }));
  }

  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    setSaving(true);
    try {
      const body = {
        ...form,
        grade: Number(form.grade),
        durationMinutes: Number(form.durationMinutes),
        passingMarkPercent: Number(form.passingMarkPercent),
      };
      if (isEdit) {
        await api.put(`/teacher/papers/${id}`, body);
        navigate('/teacher');
      } else {
        const created = await api.post('/teacher/papers', body);
        navigate(`/teacher/papers/${created.id}/questions`);
      }
    } catch (e) {
      setError(e.message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="form-page">
      <h2>{isEdit ? 'Edit Paper' : 'New Exam Paper'}</h2>
      <form onSubmit={handleSubmit} className="card-form">
        <label htmlFor="title">Paper Title</label>
        <input id="title" value={form.title} onChange={(e) => set('title', e.target.value)} required />

        <label htmlFor="description">Description</label>
        <textarea id="description" rows={2} value={form.description} onChange={(e) => set('description', e.target.value)} />

        <div className="form-row">
          <div>
            <label htmlFor="grade">Grade</label>
            <select id="grade" value={form.grade} onChange={(e) => set('grade', e.target.value)}>
              <option value={10}>Grade 10</option>
              <option value={11}>Grade 11</option>
            </select>
          </div>
          <div>
            <label htmlFor="subject">Subject</label>
            <input id="subject" value={form.subject} onChange={(e) => set('subject', e.target.value)} required />
          </div>
          <div>
            <label htmlFor="unit">Unit</label>
            <input id="unit" value={form.unit} onChange={(e) => set('unit', e.target.value)} placeholder="e.g. Unit 5" />
          </div>
        </div>

        <div className="form-row">
          <div>
            <label htmlFor="duration">Duration (minutes)</label>
            <input id="duration" type="number" min={1} value={form.durationMinutes}
                   onChange={(e) => set('durationMinutes', e.target.value)} required />
          </div>
          <div>
            <label htmlFor="pass">Passing Mark (%)</label>
            <input id="pass" type="number" min={0} max={100} value={form.passingMarkPercent}
                   onChange={(e) => set('passingMarkPercent', e.target.value)} required />
          </div>
        </div>

        <label className="checkbox-row">
          <input type="checkbox" checked={form.showExplanations}
                 onChange={(e) => set('showExplanations', e.target.checked)} />
          Show explanations to students on their result page
        </label>

        {error && <div className="auth-error">{error}</div>}

        <div className="form-actions">
          <button type="button" className="secondary" onClick={() => navigate('/teacher')}>Cancel</button>
          <button type="submit" disabled={saving}>{saving ? 'Saving…' : isEdit ? 'Save Changes' : 'Create & Add Questions'}</button>
        </div>
      </form>
    </div>
  );
}
