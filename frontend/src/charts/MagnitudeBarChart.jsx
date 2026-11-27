import { useId } from 'react';
import { Bar, BarChart, CartesianGrid, LabelList, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { useChartColors } from './theme';

function ValueTooltip({ active, payload, label, colors, unit }) {
  if (!active || !payload?.length) return null;
  return (
    <div style={{ background: colors.surface, border: `1px solid ${colors.gridline}`, borderRadius: 10, padding: '8px 12px', fontSize: 13, color: colors.textPrimary, boxShadow: '0 8px 24px rgba(0,0,0,.18)' }}>
      <div style={{ color: colors.textSecondary, marginBottom: 2, maxWidth: 260 }}>{label}</div>
      <div style={{ fontWeight: 800 }}>{payload[0].value}{unit}</div>
    </div>
  );
}

const shorten = (s) => (typeof s === 'string' && s.length > 24 ? `${s.slice(0, 23)}…` : s);

/** A horizontal bar chart for comparing magnitude across categories (units, subjects, papers, questions). */
export function MagnitudeBarChart({ data, dataKey, nameKey, unit = '%', height = 260 }) {
  const colors = useChartColors();
  const gid = useId().replace(/:/g, '');
  if (!data || data.length === 0) return <p className="text-muted">No data yet.</p>;

  return (
    <ResponsiveContainer width="100%" height={Math.max(height, data.length * 38)}>
      <BarChart data={data} layout="vertical" margin={{ top: 4, right: 48, bottom: 4, left: 4 }}>
        <defs>
          <linearGradient id={gid} x1="0" y1="0" x2="1" y2="0">
            <stop offset="0%" stopColor={colors.sequential} stopOpacity={0.45} />
            <stop offset="100%" stopColor={colors.sequential} stopOpacity={1} />
          </linearGradient>
        </defs>
        <CartesianGrid horizontal={false} stroke={colors.gridline} strokeDasharray="3 4" />
        <XAxis type="number" domain={[0, 100]} tick={{ fill: colors.textMuted, fontSize: 12 }} axisLine={false} tickLine={false} />
        <YAxis type="category" dataKey={nameKey} width={170} tickFormatter={shorten} tick={{ fill: colors.textSecondary, fontSize: 12 }} axisLine={false} tickLine={false} />
        <Tooltip content={<ValueTooltip colors={colors} unit={unit} />} cursor={{ fill: colors.gridline, opacity: 0.35 }} />
        <Bar dataKey={dataKey} fill={`url(#${gid})`} radius={[0, 10, 10, 0]} barSize={18} isAnimationActive={false}>
          <LabelList dataKey={dataKey} position="right" formatter={(v) => `${v}${unit}`} fill={colors.textSecondary} fontSize={12} fontWeight={700} />
        </Bar>
      </BarChart>
    </ResponsiveContainer>
  );
}
