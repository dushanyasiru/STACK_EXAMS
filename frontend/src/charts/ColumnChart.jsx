import { Bar, BarChart, CartesianGrid, LabelList, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { useChartColors } from './theme';

function ValueTooltip({ active, payload, label, colors, unit }) {
  if (!active || !payload?.length) return null;
  return (
    <div style={{ background: colors.surface, border: `1px solid ${colors.gridline}`, borderRadius: 8, padding: '8px 12px', fontSize: 13, color: colors.textPrimary }}>
      <div style={{ color: colors.textSecondary, marginBottom: 2 }}>{label}</div>
      <div style={{ fontWeight: 700 }}>{payload[0].value}{unit}</div>
    </div>
  );
}

/** A single-hue column chart for a magnitude compared across an ordered sequence (e.g. months). */
export function ColumnChart({ data, dataKey, nameKey, unit = '%', height = 240 }) {
  const colors = useChartColors();
  if (!data || data.length === 0) return <p className="text-muted">No data yet.</p>;

  return (
    <ResponsiveContainer width="100%" height={height}>
      <BarChart data={data} margin={{ top: 20, right: 10, bottom: 4, left: -10 }}>
        <CartesianGrid vertical={false} stroke={colors.gridline} />
        <XAxis dataKey={nameKey} stroke={colors.baseline} tick={{ fill: colors.textMuted, fontSize: 12 }} axisLine={{ stroke: colors.baseline }} tickLine={false} />
        <YAxis domain={[0, 100]} stroke={colors.baseline} tick={{ fill: colors.textMuted, fontSize: 12 }} axisLine={{ stroke: colors.baseline }} tickLine={false} />
        <Tooltip content={<ValueTooltip colors={colors} unit={unit} />} cursor={{ fill: colors.gridline, opacity: 0.4 }} />
        <Bar dataKey={dataKey} fill={colors.sequential} radius={[4, 4, 0, 0]} barSize={24}>
          <LabelList dataKey={dataKey} position="top" formatter={(v) => `${v}${unit}`} fill={colors.textSecondary} fontSize={12} />
        </Bar>
      </BarChart>
    </ResponsiveContainer>
  );
}
