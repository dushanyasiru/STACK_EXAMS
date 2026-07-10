import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../../api/client';

export default function PapersList() {
  const [papers, setPapers] = useState(null);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  function reload() {
    api.get('/teacher/papers').then(setPapers).catch((e) => setError(e.message));
  }

  useEffect(reload, []);

  async function togglePublish(paper) {
    setError('');
    try {
      const path = paper.status === 'PUBLISHED'
        ? `/teacher/papers/${paper.id}/unpublish`
        : `/teacher/papers/${paper.id}/publish`;
      await api.post(path);
      reload();
    } catch (e) {
      setError(e.message);
    }
  }

  async function remove(paper) {
    if (!confirm(`Delete "${paper.title}"? This also permanently deletes any student attempts and results recorded against it. This cannot be undone.`)) return;
    setError('');
    try {
      await api.del(`/teacher/papers/${paper.id}`);
      reload();
    } catch (e) {
      setError(e.message);
    }
  }

  return (
    <div>
      <div className="page-header">
        <h2>Exam Papers</h2>
        <button onClick={() => navigate('/teacher/papers/new')}>+ New Paper</button>
      </div>

      {error && <div className="auth-error">{error}</div>}

      {!papers ? (
        <p>Loading…</p>
      ) : papers.length === 0 ? (
        <p className="text-muted">No papers yet. Create your first one.</p>
      ) : (
        <table className="data-table">
          <thead>
            <tr>
              <th>Title</th>
              <th>Grade</th>
              <th>Subject / Unit</th>
              <th>Questions</th>
              <th>Duration</th>
              <th>Status</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            {papers.map((p) => (
              <tr key={p.id}>
                <td>{p.title}</td>
                <td>{p.grade}</td>
                <td>{p.subject}{p.unit ? ` — ${p.unit}` : ''}</td>
                <td>{p.numQuestions}</td>
                <td>{p.durationMinutes} min</td>
                <td><span className={`status-badge status-${p.status.toLowerCase()}`}>{p.status}</span></td>
                <td className="row-actions">
                  <button className="link-button" onClick={() => navigate(`/teacher/papers/${p.id}/questions`)}>Questions</button>
                  <button className="link-button" onClick={() => navigate(`/teacher/papers/${p.id}/analytics`)}>Analytics</button>
                  <button className="link-button" onClick={() => navigate(`/teacher/papers/${p.id}/edit`)}>Edit</button>
                  <button className="link-button" onClick={() => togglePublish(p)}>
                    {p.status === 'PUBLISHED' ? 'Unpublish' : 'Publish'}
                  </button>
                  <button className="link-button danger" onClick={() => remove(p)}>Delete</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
}
