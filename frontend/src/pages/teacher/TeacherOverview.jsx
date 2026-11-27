import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowRight, BarChart3, ClipboardCheck, CircleAlert, FileText, Flame, Globe, Layers, Medal, Search, Trophy, Users } from 'lucide-react';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';
import { PageHeader } from '../../components/PageHeader';
import { ScoreBar } from '../../components/ScoreBar';
import { toneFor } from '../../components/StatTile';
import { ScoreGauge } from '../../charts/ScoreGauge';
import { BandDonut } from '../../charts/BandDonut';

const FILTERS = [
  { id: 'all', label: 'All' },
  { id: 'attempted', label: 'Attempted' },
  { id: 'none', label: 'No attempts' },
];

/** Ranked list: position badge, full paper title, attempts, coloured score bar. */
function RankList({ items, empty, onOpen, icon: Icon }) {
  if (items.length === 0) return <div className="empty-hint"><p>{empty}</p></div>;
  return (
    <ol className="rank-list">
      {items.map((p, i) => (
        <li key={p.paperId} className="rank-item" onClick={() => onOpen(p)} role="button" tabIndex={0}
            onKeyDown={(e) => e.key === 'Enter' && onOpen(p)}>
          <span className={`rank-pos tone-${toneFor(p.averagePercentage)}`}>{Icon && i === 0 ? <Icon size={16} /> : i + 1}</span>
          <div className="rank-main">
            <div className="rank-title" title={p.paperTitle}>{p.paperTitle}</div>
            <div className="rank-sub"><Users size={13} /> {p.attemptedCount} {p.attemptedCount === 1 ? 'attempt' : 'attempts'}</div>
          </div>
          <ScoreBar value={p.averagePercentage} />
        </li>
      ))}
    </ol>
  );
}

export default function TeacherOverview() {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState('all');
  const navigate = useNavigate();

  useEffect(() => {
    api.get('/teacher/analytics/overview').then(setData).catch((e) => setError(e.message));
  }, []);

  const attempted = useMemo(() => (data ? data.paperPerformance.filter((p) => p.attemptedCount > 0) : []), [data]);
  const rows = useMemo(() => {
    if (!data) return [];
    const q = query.trim().toLowerCase();
    return data.paperPerformance
      .filter((p) => (filter === 'attempted' ? p.attemptedCount > 0 : filter === 'none' ? p.attemptedCount === 0 : true))
      .filter((p) => !q || p.paperTitle.toLowerCase().includes(q));
  }, [data, query, filter]);

  if (error) return <div className="auth-error">{error}</div>;
  if (!data) return <Loading />;

  const open = (p) => navigate(`/teacher/papers/${p.paperId}/analytics`);
  const byScoreDesc = [...attempted].sort((a, b) => b.averagePercentage - a.averagePercentage);
  const top = byScoreDesc.slice(0, 5);
  const needs = [...attempted].sort((a, b) => a.averagePercentage - b.averagePercentage).filter((p) => p.averagePercentage < 75).slice(0, 5);
  const busiest = [...attempted].sort((a, b) => b.attemptedCount - a.attemptedCount).slice(0, 5);
  const maxAttempts = Math.max(1, ...busiest.map((p) => p.attemptedCount));

  const bands = [
    { name: 'Strong (75%+)', value: attempted.filter((p) => p.averagePercentage >= 75).length, color: 'var(--ok)' },
    { name: 'Fair (50–74%)', value: attempted.filter((p) => p.averagePercentage >= 50 && p.averagePercentage < 75).length, color: 'var(--warn)' },
    { name: 'Needs work (<50%)', value: attempted.filter((p) => p.averagePercentage < 50).length, color: 'var(--danger)' },
    { name: 'Not attempted', value: data.paperPerformance.length - attempted.length, color: 'var(--border)' },
  ];
  const verdict = data.totalAttempts === 0 ? 'No attempts yet'
    : data.averagePercentage >= 75 ? 'Strong results overall' : data.averagePercentage >= 50 ? 'Room to grow' : 'Needs attention';

  return (
    <div className="ta">
      <PageHeader icon={BarChart3} title="Teaching Analytics" subtitle="How your papers are performing across all students." />

      <section className="ta-hero">
        <ScoreGauge value={data.averagePercentage} />
        <div className="ta-hero-text">
          <span className="eyebrow">Overall performance</span>
          <h3>{verdict}</h3>
          <p>{data.totalAttempts} {data.totalAttempts === 1 ? 'attempt' : 'attempts'} across {attempted.length} {attempted.length === 1 ? 'paper' : 'papers'}</p>
        </div>
        <div className="ta-hero-stats">
          <div><FileText size={20} /><b>{data.totalPapers}</b><span>Total papers</span></div>
          <div><Globe size={20} /><b>{data.publishedPapers}</b><span>Published</span></div>
          <div><ClipboardCheck size={20} /><b>{data.totalAttempts}</b><span>Attempts</span></div>
          <div><Layers size={20} /><b>{attempted.length}</b><span>Papers attempted</span></div>
        </div>
      </section>

      <div className="ta-grid">
        <section className="card ta-card">
          <h3 className="card-title"><Layers size={18} /> Score bands</h3>
          <BandDonut data={bands} />
        </section>

        <section className="card ta-card">
          <h3 className="card-title"><Trophy size={18} /> Top performing papers</h3>
          <RankList items={top} icon={Medal} empty="Papers appear here once students attempt them." onOpen={open} />
        </section>

        <section className="card ta-card">
          <h3 className="card-title"><CircleAlert size={18} /> Needs attention</h3>
          <RankList items={needs} empty="Great news - every attempted paper averages 75% or more." onOpen={open} />
        </section>

        <section className="card ta-card ta-wide">
          <h3 className="card-title"><Flame size={18} /> Most attempted</h3>
          {busiest.length === 0 ? <div className="empty-hint"><p>No attempts yet.</p></div> : (
            <ul className="attempt-bars">
              {busiest.map((p) => (
                <li key={p.paperId} onClick={() => open(p)} role="button" tabIndex={0} onKeyDown={(e) => e.key === 'Enter' && open(p)}>
                  <span className="attempt-title" title={p.paperTitle}>{p.paperTitle}</span>
                  <div className="attempt-track"><div className="attempt-fill" style={{ width: `${(p.attemptedCount / maxAttempts) * 100}%` }} /></div>
                  <b>{p.attemptedCount}</b>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>

      <section className="card">
        <div className="card-toolbar">
          <h3 className="card-title"><FileText size={18} /> All papers <span className="count-pill">{rows.length}</span></h3>
          <div className="toolbar-right">
            <label className="search-box">
              <Search size={16} />
              <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Search papers…" aria-label="Search papers" />
            </label>
            <div className="chip-group" role="tablist">
              {FILTERS.map((f) => (
                <button key={f.id} type="button" role="tab" aria-selected={filter === f.id}
                        className={`chip${filter === f.id ? ' chip-on' : ''}`} onClick={() => setFilter(f.id)}>{f.label}</button>
              ))}
            </div>
          </div>
        </div>

        {rows.length === 0 ? (
          <div className="empty-hint"><p>No papers match your search.</p></div>
        ) : (
          <ul className="paper-rows">
            {rows.map((p) => (
              <li key={p.paperId} className="paper-row">
                <div className="paper-row-main">
                  <div className="paper-row-title">{p.paperTitle}</div>
                  <div className="paper-row-meta"><Users size={14} /> {p.attemptedCount} {p.attemptedCount === 1 ? 'attempt' : 'attempts'}</div>
                </div>
                <div className="paper-row-score">
                  {p.attemptedCount > 0 ? <ScoreBar value={p.averagePercentage} /> : <span className="muted-pill">Not attempted yet</span>}
                </div>
                <button className="secondary btn-sm" onClick={() => open(p)}>Details <ArrowRight size={15} /></button>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
