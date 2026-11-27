import { useId } from 'react';
import { Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { useChartColors } from './theme';

function TrendTooltip({ active, payload, label, colors, unit }) {
  if (!active || !payload?.length) return null;
  const p = payload[0].payload;
  return (
    <div style={{ background: colors.surface, border: `1px solid ${colors.gridline}`, borderRadius: 10, padding: '8px 12px', fontSize: 13, color: colors.textPrimary, boxShadow: '0 8px 24px rgba(0,0,0,.18)' }}>
      <div style={{ color: colors.textSecondary, marginBottom: 2 }}>{label}</div>
      {p.paperTitle && <div style={{ color: colors.textSecondary, fontSize: 12 }}>{p.paperTitle}</div>}
      <div style={{ fontWeight: 800 }}>{payload[0].value}{unit}</div>
    </div>
  );
}

/** A single-series area chart for a value trending over time (percentage per attempt or per month). */
export function TrendLineChart({ data, dataKey, xKey, unit = '%', height = 240 }) {
  const colors = useChartColors();
  const gid = useId().replace(/:/g, '');
  if (!data || data.length === 0) return <p className="text-muted">No data yet.</p>;

  return (
    <ResponsiveContainer width="100%" height={height}>
      <AreaChart data={data} margin={{ top: 10, right: 20, bottom: 4, left: -10 }}>
        <defs>
          <linearGradient id={gid} x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor={colors.sequential} stopOpacity={0.35} />
            <stop offset="100%" stopColor={colors.sequential} stopOpacity={0} />
          </linearGradient>
        </defs>
        <CartesianGrid vertical={false} stroke={colors.gridline} strokeDasharray="3 4" />
        <XAxis dataKey={xKey} tick={{ fill: colors.textMuted, fontSize: 12 }} axisLine={false} tickLine={false} />
        <YAxis domain={[0, 100]} tick={{ fill: colors.textMuted, fontSize: 12 }} axisLine={false} tickLine={false} />
        <Tooltip content={<TrendTooltip colors={colors} unit={unit} />} />
        <Area type="monotone" dataKey={dataKey} stroke={colors.sequential} strokeWidth={3} fill={`url(#${gid})`}
              dot={{ r: 4, fill: colors.sequential, strokeWidth: 2, stroke: colors.surface }}
              activeDot={{ r: 6 }} />
      </AreaChart>
    </ResponsiveContainer>
  );
}
