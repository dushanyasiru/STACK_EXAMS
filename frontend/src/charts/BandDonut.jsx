import { Cell, Pie, PieChart, ResponsiveContainer, Tooltip } from 'recharts';

/** Donut of how many papers fall in each score band. data: [{ name, value, color }] */
export function BandDonut({ data, centerLabel = 'papers' }) {
  const total = data.reduce((a, d) => a + d.value, 0);
  const shown = data.filter((d) => d.value > 0);
  if (total === 0) return <div className="empty-hint"><p>No papers yet.</p></div>;
  return (
    <div className="donut">
      <div className="donut-chart">
        <ResponsiveContainer width="100%" height={230}>
          <PieChart>
            <Pie data={shown} dataKey="value" nameKey="name" innerRadius="64%" outerRadius="92%" paddingAngle={3} stroke="none" isAnimationActive={false}>
              {shown.map((d) => <Cell key={d.name} fill={d.color} />)}
            </Pie>
            <Tooltip formatter={(v, n) => [`${v} ${v === 1 ? 'paper' : 'papers'}`, n]} />
          </PieChart>
        </ResponsiveContainer>
        <div className="donut-center"><b>{total}</b><span>{centerLabel}</span></div>
      </div>
      <ul className="donut-legend">
        {data.map((d) => (
          <li key={d.name}><i style={{ background: d.color }} /><span>{d.name}</span><b>{d.value}</b></li>
        ))}
      </ul>
    </div>
  );
}
