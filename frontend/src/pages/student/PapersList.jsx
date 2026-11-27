import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';

const STATUS_LABEL = {
  IN_PROGRESS: 'Resume Exam',
  SUBMITTED: 'View Result',
  AUTO_SUBMITTED: 'View Result',
};

export default function PapersList() {
  const [papers, setPapers] = useState(null);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  useEffect(() => {
    api.get('/student/papers').then(setPapers).catch((e) => setError(e.message));
  }, []);

  function act(p) {
    if (!p.myAttemptStatus) {
      navigate(`/student/papers/${p.id}/instructions`);
    } else if (p.myAttemptStatus === 'IN_PROGRESS') {
      navigate(`/student/attempts/${p.myAttemptId}`);
    } else {
      navigate(`/student/attempts/${p.myAttemptId}/result`);
    }
  }

  function restart(p) {
    if (!confirm(`Restart "${p.title}"? This erases your current result for it.`)) return;
    navigate(`/student/papers/${p.id}/instructions`);
  }

  return (
    <div>
      <h2>Available Papers</h2>
      {error && <div className="auth-error">{error}</div>}
      {!papers ? (
        <Loading />
      ) : papers.length === 0 ? (
        <p className="text-muted">No papers published for your grade yet.</p>
      ) : (
        <div className="paper-grid">
          {papers.map((p) => (
            <div className="paper-card" key={p.id}>
              <h3>{p.title}</h3>
              <p className="text-muted">{p.subject}{p.unit ? ` — ${p.unit}` : ''}</p>
              <div className="paper-meta">
                <span>{p.numQuestions} Questions</span>
                <span>{p.durationMinutes} Minutes</span>
              </div>
              <button onClick={() => act(p)}>
                {p.myAttemptStatus ? STATUS_LABEL[p.myAttemptStatus] : 'Start Exam'}
              </button>
              {p.myCanRetake && (
                <button className="secondary" onClick={() => restart(p)}>Restart Exam</button>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
