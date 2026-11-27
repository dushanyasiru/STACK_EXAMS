import { useId } from 'react';
import { Bar, BarChart, CartesianGrid, LabelList, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { useChartColors } from './theme';

function ValueTooltip({ active, payload, label, colors, unit }) {
  if (!active || !payload?.length) return null;
  return (
    <div style={{ background: colors.surface, border: `1px solid ${colors.gridline}`, borderRadius: 10, padding: '8px 12px', fontSize: 13, color: colors.textPrimary, boxShadow: '0 8px 24px rgba(0,0,0,.18)' }}>
      <div style={{ color: colors.textSecondary, marginBottom: 2 }}>{label}</div>
      <div style={{ fontWeight: 800 }}>{payload[0].value}{unit}</div>
    </div>
  );
}

/** A column chart for a magnitude compared across an ordered sequence (e.g. months). */
export function ColumnChart({ data, dataKey, nameKey, unit = '%', height = 240 }) {
  const colors = useChartColors();
  const gid = useId().replace(/:/g, '');
  if (!data || data.length === 0) return <p className="text-muted">No data yet.</p>;

  return (
    <ResponsiveContainer width="100%" height={height}>
      <BarChart data={data} margin={{ top: 20, right: 10, bottom: 4, left: -10 }}>
        <defs>
          <linearGradient id={gid} x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor={colors.sequential} stopOpacity={1} />
            <stop offset="100%" stopColor={colors.sequential} stopOpacity={0.4} />
          </linearGradient>
        </defs>
        <CartesianGrid vertical={false} stroke={colors.gridline} strokeDasharray="3 4" />
        <XAxis dataKey={nameKey} tick={{ fill: colors.textMuted, fontSize: 12 }} axisLine={false} tickLine={false} />
        <YAxis domain={[0, 100]} tick={{ fill: colors.textMuted, fontSize: 12 }} axisLine={false} tickLine={false} />
        <Tooltip content={<ValueTooltip colors={colors} unit={unit} />} cursor={{ fill: colors.gridline, opacity: 0.35 }} />
        <Bar dataKey={dataKey} fill={`url(#${gid})`} radius={[10, 10, 0, 0]} barSize={28} isAnimationActive={false}>
          <LabelList dataKey={dataKey} position="top" formatter={(v) => `${v}${unit}`} fill={colors.textSecondary} fontSize={12} fontWeight={700} />
        </Bar>
      </BarChart>
    </ResponsiveContainer>
  );
}
