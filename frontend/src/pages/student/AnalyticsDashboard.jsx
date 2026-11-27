import { useEffect, useState } from 'react';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';
import { StatTile } from '../../components/StatTile';
import { MagnitudeBarChart } from '../../charts/MagnitudeBarChart';
import { TrendLineChart } from '../../charts/TrendLineChart';
import { ColumnChart } from '../../charts/ColumnChart';
import { StrengthRadarChart } from '../../charts/StrengthRadarChart';

export default function AnalyticsDashboard() {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/student/analytics').then(setData).catch((e) => setError(e.message));
  }, []);

  if (error) return <div className="auth-error">{error}</div>;
  if (!data) return <Loading />;

  if (data.totalAttempts === 0) {
    return (
      <div>
        <h2>My Analytics</h2>
        <p className="text-muted">Complete an exam to start seeing your progress here.</p>
      </div>
    );
  }

  const radarData = data.byUnit.map((u) => ({ label: u.label, value: u.avgPercentage }));

  return (
    <div>
      <h2>My Analytics</h2>

      <div className="stat-tile-row">
        <StatTile label="Papers completed" value={data.totalAttempts} />
        <StatTile label="Average score" value={`${data.averagePercentage}%`} />
        <StatTile label="Highest score" value={`${data.highestPercentage}%`} />
        <StatTile label="Lowest score" value={`${data.lowestPercentage}%`} />
      </div>

      <div className="analytics-grid">
        <section className="card">
          <h3>Performance Trend</h3>
          <TrendLineChart data={data.trend} dataKey="percentage" xKey="date" />
        </section>

        <section className="card">
          <h3>Strengths &amp; Weaknesses</h3>
          <StrengthRadarChart data={radarData} />
        </section>

        <section className="card">
          <h3>Marks by Unit</h3>
          <MagnitudeBarChart data={data.byUnit} dataKey="avgPercentage" nameKey="label" />
        </section>

        <section className="card">
          <h3>Subject-wise Performance</h3>
          <MagnitudeBarChart data={data.bySubject} dataKey="avgPercentage" nameKey="label" />
        </section>

        <section className="card analytics-full-width">
          <h3>Monthly Improvement</h3>
          <ColumnChart data={data.monthlyImprovement} dataKey="avgPercentage" nameKey="label" />
        </section>
      </div>
    </div>
  );
}
