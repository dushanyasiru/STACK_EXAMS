import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowRight, BarChart3, CalendarRange, Gauge, Layers, LineChart, Radar, Sparkles, Target, TrendingDown, TrendingUp, Trophy, Lightbulb } from 'lucide-react';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';
import { PageHeader } from '../../components/PageHeader';
import { StatTile, toneFor } from '../../components/StatTile';
import { MagnitudeBarChart } from '../../charts/MagnitudeBarChart';
import { TrendLineChart } from '../../charts/TrendLineChart';
import { ColumnChart } from '../../charts/ColumnChart';
import { StrengthRadarChart } from '../../charts/StrengthRadarChart';

export default function AnalyticsDashboard() {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  useEffect(() => {
    api.get('/student/analytics').then(setData).catch((e) => setError(e.message));
  }, []);

  if (error) return <div className="auth-error">{error}</div>;
  if (!data) return <Loading />;

  if (data.totalAttempts === 0) {
    return (
      <div>
        <PageHeader icon={BarChart3} title="My Analytics" subtitle="Your progress, strengths and weak spots." />
        <div className="card empty-state">
          <span className="empty-icon"><Sparkles size={30} /></span>
          <h3>Your analytics will appear here</h3>
          <p className="text-muted">Complete an exam to start seeing your progress.</p>
          <button onClick={() => navigate('/student')}>Browse available papers <ArrowRight size={16} /></button>
        </div>
      </div>
    );
  }

  const radarData = data.byUnit.map((u) => ({ label: u.label, value: u.avgPercentage }));
  const units = [...data.byUnit].sort((a, b) => b.avgPercentage - a.avgPercentage);
  const bestUnit = units[0];
  const weakUnit = units.length > 1 ? units[units.length - 1] : null;
  const trend = data.trend || [];
  const improving = trend.length >= 2 ? trend[trend.length - 1].percentage - trend[0].percentage : null;

  return (
    <div>
      <PageHeader icon={BarChart3} title="My Analytics" subtitle="Your progress, strengths and weak spots." />

      <div className="stat-tile-row">
        <StatTile icon={Layers} label="Papers completed" value={data.totalAttempts} />
        <StatTile icon={Gauge} tone={toneFor(data.averagePercentage)} label="Average score" value={`${data.averagePercentage}%`} />
        <StatTile icon={Trophy} tone="ok" label="Highest score" value={`${data.highestPercentage}%`} />
        <StatTile icon={Target} tone={toneFor(data.lowestPercentage)} label="Lowest score" value={`${data.lowestPercentage}%`} />
      </div>

      <div className="insights">
        {bestUnit && <div className="insight tone-ok"><TrendingUp size={18} /><div><span>Strongest unit</span><b>{bestUnit.label}</b><em>{bestUnit.avgPercentage}% average</em></div></div>}
        {weakUnit && <div className="insight tone-danger"><TrendingDown size={18} /><div><span>Focus on</span><b>{weakUnit.label}</b><em>{weakUnit.avgPercentage}% average</em></div></div>}
        {improving !== null && (
          <div className={`insight tone-${improving >= 0 ? 'ok' : 'warn'}`}><Lightbulb size={18} />
            <div><span>Since your first paper</span><b>{improving >= 0 ? 'Improving' : 'Dipped a little'}</b><em>{improving >= 0 ? '+' : ''}{Math.round(improving * 10) / 10} points</em></div>
          </div>
        )}
      </div>

      <div className="analytics-grid">
        <section className="card">
          <h3 className="card-title"><LineChart size={18} /> Performance trend</h3>
          <TrendLineChart data={data.trend} dataKey="percentage" xKey="date" />
        </section>

        <section className="card">
          <h3 className="card-title"><Radar size={18} /> Strengths &amp; weaknesses</h3>
          <StrengthRadarChart data={radarData} />
        </section>

        <section className="card">
          <h3 className="card-title"><Layers size={18} /> Marks by unit</h3>
          <MagnitudeBarChart data={data.byUnit} dataKey="avgPercentage" nameKey="label" />
        </section>

        <section className="card">
          <h3 className="card-title"><BarChart3 size={18} /> Subject-wise performance</h3>
          <MagnitudeBarChart data={data.bySubject} dataKey="avgPercentage" nameKey="label" />
        </section>

        <section className="card analytics-full-width">
          <h3 className="card-title"><CalendarRange size={18} /> Monthly improvement</h3>
          <ColumnChart data={data.monthlyImprovement} dataKey="avgPercentage" nameKey="label" />
        </section>
      </div>
    </div>
  );
}
