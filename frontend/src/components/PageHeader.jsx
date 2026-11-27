/** Page title with an icon badge and a one-line description. `children` renders on the right (actions). */
export function PageHeader({ icon: Icon, title, subtitle, children }) {
  return (
    <div className="page-title">
      <div className="page-title-main">
        {Icon && <span className="page-title-icon"><Icon size={22} strokeWidth={2.2} /></span>}
        <div>
          <h2>{title}</h2>
          {subtitle && <p className="text-muted">{subtitle}</p>}
        </div>
      </div>
      {children && <div className="page-title-actions">{children}</div>}
    </div>
  );
}
