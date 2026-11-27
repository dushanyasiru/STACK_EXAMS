import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowRight, Award, Calendar, CheckCircle2, ClipboardList, Gauge, History, Trophy } from 'lucide-react';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';
import { PageHeader } from '../../components/PageHeader';
import { ScoreBar } from '../../components/ScoreBar';
import { StatTile, toneFor } from '../../components/StatTile';

export default function ResultHistory() {
  const [results, setResults] = useState(null);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  useEffect(() => {
    api.get('/student/results').then(setResults).catch((e) => setError(e.message));
  }, []);

  const summary = useMemo(() => {
    if (!results || results.length === 0) return null;
    const pcts = results.map((r) => Number(r.percentage) || 0);
    return {
      count: results.length,
      avg: Math.round((pcts.reduce((a, b) => a + b, 0) / pcts.length) * 10) / 10,
      best: Math.max(...pcts),
      passed: results.filter((r) => r.passed).length,
    };
  }, [results]);

  return (
    <div>
      <PageHeader icon={History} title="Result History" subtitle="Every paper you have completed, newest first." />
      {error && <div className="auth-error">{error}</div>}

      {!results ? (
        <Loading />
      ) : results.length === 0 ? (
        <div className="card empty-state">
          <span className="empty-icon"><ClipboardList size={30} /></span>
          <h3>No exams completed yet</h3>
          <p className="text-muted">Finish a paper and your result will show up here.</p>
          <button onClick={() => navigate('/student')}>Browse available papers <ArrowRight size={16} /></button>
        </div>
      ) : (
        <>
          <div className="stat-tile-row">
            <StatTile icon={CheckCircle2} label="Papers completed" value={summary.count} hint={`${summary.passed} passed`} />
            <StatTile icon={Gauge} tone={toneFor(summary.avg)} label="Average score" value={`${summary.avg}%`} />
            <StatTile icon={Trophy} tone="ok" label="Best score" value={`${summary.best}%`} />
          </div>

          <ul className="result-list">
            {results.map((r) => (
              <li key={r.attemptId} className="result-item">
                <span className={`grade-badge tone-${r.passed ? toneFor(r.percentage) : 'danger'}`} title="Grade">{r.grade}</span>
                <div className="result-item-main">
                  <div className="result-item-title">{r.paperTitle}</div>
                  <div className="result-item-meta">
                    <span><Calendar size={14} /> {new Date(r.submittedAt).toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' })}</span>
                    <span><Award size={14} /> {r.totalMarks}/{r.maxMarks} marks</span>
                  </div>
                </div>
                <div className="result-item-score"><ScoreBar value={r.percentage} /></div>
                <button className="secondary btn-sm" onClick={() => navigate(`/student/attempts/${r.attemptId}/result`)}>
                  View <ArrowRight size={15} />
                </button>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  );
}
