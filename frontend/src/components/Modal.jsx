/** Confirm/notice dialog. Replaces the inline modal markup and native confirm(). */
export function Modal({ icon, title, children, confirmLabel = 'OK', cancelLabel = 'Cancel',
                        danger = false, busy = false, onConfirm, onCancel }) {
  return (
    <div className="modal-backdrop" onClick={onCancel}>
      <div className="modal" role="dialog" aria-modal="true" onClick={(e) => e.stopPropagation()}>
        {icon && <div className="modal-icon">{icon}</div>}
        <h3>{title}</h3>
        <div className="text-muted" style={{ fontSize: 15 }}>{children}</div>
        <div className="form-actions">
          {onCancel && <button className="secondary" onClick={onCancel}>{cancelLabel}</button>}
          <button onClick={onConfirm} disabled={busy}
                  style={danger ? { background: 'var(--danger)', boxShadow: 'none', color: '#fff' } : undefined}>
            {busy ? 'Please wait…' : confirmLabel}
          </button>
        </div>
      </div>
    </div>
  );
}
