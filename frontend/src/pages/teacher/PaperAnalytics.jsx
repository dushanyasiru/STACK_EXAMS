import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';
import { StatTile } from '../../components/StatTile';
import { MagnitudeBarChart } from '../../charts/MagnitudeBarChart';

export default function PaperAnalytics() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [paper, setPaper] = useState(null);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get(`/teacher/papers/${id}`).then(setPaper).catch((e) => setError(e.message));
    api.get(`/teacher/papers/${id}/analytics`).then(setData).catch((e) => setError(e.message));
  }, [id]);

  if (error) return <div className="auth-error">{error}</div>;
  if (!paper || !data) return <Loading />;

  if (data.attemptedCount === 0) {
    return (
      <div>
        <button className="link-button" onClick={() => navigate('/teacher')}>&larr; Back to papers</button>
        <h2>{paper.title}</h2>
        <p className="text-muted">No students have attempted this paper yet.</p>
      </div>
    );
  }

  // questionStats arrives sorted ascending by correctPercent (hardest first).
  // A 40-bar chart is unwieldy (>~7 categories reads better as a table), so the
  // chart highlights only the hardest questions; the full breakdown is a table.
  const hardestChartData = data.questionStats.slice(0, 10).map((q) => ({
    label: `Q${q.orderIndex}`,
    avgPercentage: q.correctPercent,
  }));

  return (
    <div>
      <button className="link-button" onClick={() => navigate('/teacher')}>&larr; Back to papers</button>
      <h2>{paper.title}</h2>

      <div className="stat-tile-row">
        <StatTile label="Students attempted" value={data.attemptedCount} />
        <StatTile label="Average mark" value={`${data.averagePercentage}%`} />
        <StatTile label="Highest mark" value={`${data.highestPercentage}%`} />
        <StatTile label="Lowest mark" value={`${data.lowestPercentage}%`} />
      </div>

      <section className="card">
        <h3>Hardest Questions (% answered correctly)</h3>
        <MagnitudeBarChart data={hardestChartData} dataKey="avgPercentage" nameKey="label" />
      </section>

      <section className="card">
        <h3>All Questions — Difficulty Breakdown</h3>
        <div className="table-wrap"><table className="data-table">
          <thead><tr><th>#</th><th>Question</th><th>Correct</th><th>Answered</th></tr></thead>
          <tbody>
            {data.questionStats.map((q) => (
              <tr key={q.orderIndex} className={q.correctPercent < 50 ? 'row-warning' : ''}>
                <td>Q{q.orderIndex}</td>
                <td className="q-cell">{q.questionText}</td>
                <td>{q.correctPercent}%</td>
                <td>{q.timesAnswered}</td>
              </tr>
            ))}
          </tbody>
        </table></div>
      </section>

      <section className="card">
        <h3>Student Ranking</h3>
        <div className="table-wrap"><table className="data-table">
          <thead><tr><th>#</th><th>Student</th><th>Score</th><th>Percentage</th><th>Submitted</th></tr></thead>
          <tbody>
            {data.ranking.map((r, i) => (
              <tr key={i}>
                <td>{i + 1}</td>
                <td>{r.studentName}</td>
                <td>{r.totalMarks}/{r.maxMarks}</td>
                <td>{r.percentage}%</td>
                <td>{new Date(r.submittedAt).toLocaleDateString()}</td>
              </tr>
            ))}
          </tbody>
        </table></div>
      </section>
    </div>
  );
}
