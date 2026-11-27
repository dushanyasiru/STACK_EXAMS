import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';

export default function ResultHistory() {
  const [results, setResults] = useState(null);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  useEffect(() => {
    api.get('/student/results').then(setResults).catch((e) => setError(e.message));
  }, []);

  return (
    <div>
      <h2>Result History</h2>
      {error && <div className="auth-error">{error}</div>}
      {!results ? (
        <Loading />
      ) : results.length === 0 ? (
        <p className="text-muted">No exams completed yet.</p>
      ) : (
        <div className="table-wrap"><table className="data-table">
          <thead>
            <tr><th>Paper</th><th>Score</th><th>Percentage</th><th>Grade</th><th>Date</th><th></th></tr>
          </thead>
          <tbody>
            {results.map((r) => (
              <tr key={r.attemptId}>
                <td>{r.paperTitle}</td>
                <td>{r.totalMarks}/{r.maxMarks}</td>
                <td>{r.percentage}%</td>
                <td><span className={`status-badge ${r.passed ? 'status-published' : 'status-draft'}`}>{r.grade}</span></td>
                <td>{new Date(r.submittedAt).toLocaleDateString()}</td>
                <td><button className="link-button" onClick={() => navigate(`/student/attempts/${r.attemptId}/result`)}>View</button></td>
              </tr>
            ))}
          </tbody>
        </table></div>
      )}
    </div>
  );
}
