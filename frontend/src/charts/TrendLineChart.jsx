import { CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { useChartColors } from './theme';

function TrendTooltip({ active, payload, label, colors, unit }) {
  if (!active || !payload?.length) return null;
  const p = payload[0].payload;
  return (
    <div style={{ background: colors.surface, border: `1px solid ${colors.gridline}`, borderRadius: 8, padding: '8px 12px', fontSize: 13, color: colors.textPrimary }}>
      <div style={{ color: colors.textSecondary, marginBottom: 2 }}>{label}</div>
      {p.paperTitle && <div style={{ color: colors.textSecondary, fontSize: 12 }}>{p.paperTitle}</div>}
      <div style={{ fontWeight: 700 }}>{payload[0].value}{unit}</div>
    </div>
  );
}

/** A single-series line chart for a value trending over time (percentage per attempt or per month). */
export function TrendLineChart({ data, dataKey, xKey, unit = '%', height = 240 }) {
  const colors = useChartColors();
  if (!data || data.length === 0) return <p className="text-muted">No data yet.</p>;

  return (
    <ResponsiveContainer width="100%" height={height}>
      <LineChart data={data} margin={{ top: 10, right: 20, bottom: 4, left: -10 }}>
        <CartesianGrid vertical={false} stroke={colors.gridline} />
        <XAxis dataKey={xKey} stroke={colors.baseline} tick={{ fill: colors.textMuted, fontSize: 12 }} axisLine={{ stroke: colors.baseline }} tickLine={false} />
        <YAxis domain={[0, 100]} stroke={colors.baseline} tick={{ fill: colors.textMuted, fontSize: 12 }} axisLine={{ stroke: colors.baseline }} tickLine={false} />
        <Tooltip content={<TrendTooltip colors={colors} unit={unit} />} />
        <Line type="monotone" dataKey={dataKey} stroke={colors.sequential} strokeWidth={2}
              dot={{ r: 4, fill: colors.sequential, strokeWidth: 2, stroke: colors.surface }}
              activeDot={{ r: 5 }} />
      </LineChart>
    </ResponsiveContainer>
  );
}
