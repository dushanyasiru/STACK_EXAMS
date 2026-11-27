import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';
import { StatTile } from '../../components/StatTile';
import { MagnitudeBarChart } from '../../charts/MagnitudeBarChart';

export default function TeacherOverview() {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  useEffect(() => {
    api.get('/teacher/analytics/overview').then(setData).catch((e) => setError(e.message));
  }, []);

  if (error) return <div className="auth-error">{error}</div>;
  if (!data) return <Loading />;

  const chartData = data.paperPerformance
    .filter((p) => p.attemptedCount > 0)
    .map((p) => ({ label: p.paperTitle, avgPercentage: p.averagePercentage }));

  return (
    <div>
      <h2>Teaching Analytics</h2>

      <div className="stat-tile-row">
        <StatTile label="Total papers" value={data.totalPapers} />
        <StatTile label="Published" value={data.publishedPapers} />
        <StatTile label="Total attempts" value={data.totalAttempts} />
        <StatTile label="Average score" value={`${data.averagePercentage}%`} />
      </div>

      <section className="card">
        <h3>Paper Performance</h3>
        <MagnitudeBarChart data={chartData} dataKey="avgPercentage" nameKey="label" />
      </section>

      <section className="card">
        <h3>All Papers</h3>
        <div className="table-wrap"><table className="data-table">
          <thead><tr><th>Paper</th><th>Attempted</th><th>Average</th><th></th></tr></thead>
          <tbody>
            {data.paperPerformance.map((p) => (
              <tr key={p.paperId}>
                <td>{p.paperTitle}</td>
                <td>{p.attemptedCount}</td>
                <td>{p.attemptedCount > 0 ? `${p.averagePercentage}%` : '—'}</td>
                <td><button className="link-button" onClick={() => navigate(`/teacher/papers/${p.paperId}/analytics`)}>Details</button></td>
              </tr>
            ))}
          </tbody>
        </table></div>
      </section>
    </div>
  );
}
