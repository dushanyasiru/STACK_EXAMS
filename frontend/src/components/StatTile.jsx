/** KPI card: tinted icon, big number, label and an optional hint line. tone: primary | ok | warn | danger */
export function StatTile({ label, value, icon: Icon, tone = 'primary', hint }) {
  return (
    <div className={`stat-card tone-${tone}`}>
      {Icon && <span className="stat-card-icon"><Icon size={22} strokeWidth={2.2} /></span>}
      <div className="stat-card-body">
        <div className="stat-card-label">{label}</div>
        <div className="stat-card-value">{value}</div>
        {hint && <div className="stat-card-hint">{hint}</div>}
      </div>
    </div>
  );
}

/** Colour band for a percentage score. */
export function toneFor(pct) {
  if (pct == null) return 'primary';
  if (pct >= 75) return 'ok';
  if (pct >= 50) return 'warn';
  return 'danger';
}
