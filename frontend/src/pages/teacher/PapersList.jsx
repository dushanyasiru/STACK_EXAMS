import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';
import { Modal } from '../../components/Modal';

export default function PapersList() {
  const [papers, setPapers] = useState(null);
  const [error, setError] = useState('');
  const [toDelete, setToDelete] = useState(null);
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
    setError('');
    try {
      await api.del(`/teacher/papers/${paper.id}`);
      setToDelete(null);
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
        <Loading />
      ) : papers.length === 0 ? (
        <p className="text-muted">No papers yet. Create your first one.</p>
      ) : (
        <div className="table-wrap"><table className="data-table">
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
                  <button className="link-button danger" onClick={() => setToDelete(p)}>Delete</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table></div>
      )}
      {toDelete && (
        <Modal icon="🗑️" title="Delete paper?" confirmLabel="Delete" danger
               onConfirm={() => remove(toDelete)} onCancel={() => setToDelete(null)}>
          “{toDelete.title}” and all student attempts and results recorded against it will be permanently deleted. This cannot be undone.
        </Modal>
      )}
    </div>
  );
}
