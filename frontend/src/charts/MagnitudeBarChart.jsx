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

/** A single-hue horizontal bar chart for comparing magnitude across categories (units, subjects, papers, questions). */
export function MagnitudeBarChart({ data, dataKey, nameKey, unit = '%', height = 260 }) {
  const colors = useChartColors();
  if (!data || data.length === 0) return <p className="text-muted">No data yet.</p>;

  return (
    <ResponsiveContainer width="100%" height={Math.max(height, data.length * 34)}>
      <BarChart data={data} layout="vertical" margin={{ top: 4, right: 40, bottom: 4, left: 4 }}>
        <CartesianGrid horizontal={false} stroke={colors.gridline} />
        <XAxis type="number" domain={[0, 100]} stroke={colors.baseline} tick={{ fill: colors.textMuted, fontSize: 12 }} axisLine={{ stroke: colors.baseline }} tickLine={false} />
        <YAxis type="category" dataKey={nameKey} width={140} stroke={colors.baseline} tick={{ fill: colors.textSecondary, fontSize: 12 }} axisLine={{ stroke: colors.baseline }} tickLine={false} />
        <Tooltip content={<ValueTooltip colors={colors} unit={unit} />} cursor={{ fill: colors.gridline, opacity: 0.4 }} />
        <Bar dataKey={dataKey} fill={colors.sequential} radius={[0, 4, 4, 0]} barSize={20}>
          <LabelList dataKey={dataKey} position="right" formatter={(v) => `${v}${unit}`} fill={colors.textSecondary} fontSize={12} />
        </Bar>
      </BarChart>
    </ResponsiveContainer>
  );
}
