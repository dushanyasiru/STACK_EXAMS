import { PolarAngleAxis, PolarGrid, PolarRadiusAxis, Radar, RadarChart, ResponsiveContainer, Tooltip } from 'recharts';
import { useChartColors } from './theme';

function RadarTooltip({ active, payload, colors }) {
  if (!active || !payload?.length) return null;
  const p = payload[0].payload;
  return (
    <div style={{ background: colors.surface, border: `1px solid ${colors.gridline}`, borderRadius: 8, padding: '8px 12px', fontSize: 13, color: colors.textPrimary }}>
      <div style={{ color: colors.textSecondary, marginBottom: 2 }}>{p.label}</div>
      <div style={{ fontWeight: 700 }}>{p.value}%</div>
    </div>
  );
}

/** A single-series radar chart showing relative strength across units/subjects. */
export function StrengthRadarChart({ data, height = 300 }) {
  const colors = useChartColors();
  if (!data || data.length < 3) {
    return (
      <div className="empty-hint">
        <p>Complete papers from at least <b>3 different units</b> to unlock your strengths map.</p>
      </div>
    );
  }

  return (
    <ResponsiveContainer width="100%" height={height}>
      <RadarChart data={data} outerRadius="70%">
        <PolarGrid stroke={colors.gridline} />
        <PolarAngleAxis dataKey="label" tick={{ fill: colors.textSecondary, fontSize: 12 }} />
        <PolarRadiusAxis domain={[0, 100]} tick={{ fill: colors.textMuted, fontSize: 10 }} axisLine={false} />
        <Tooltip content={<RadarTooltip colors={colors} />} />
        <Radar dataKey="value" stroke={colors.sequential} fill={colors.sequential} fillOpacity={0.28} strokeWidth={3} />
      </RadarChart>
    </ResponsiveContainer>
  );
}
