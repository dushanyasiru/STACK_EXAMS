export function Loading() {
  return (
    <div className="card" aria-busy="true">
      <div className="skeleton" style={{ width: '40%' }} />
      <div className="skeleton" />
      <div className="skeleton" style={{ width: '85%' }} />
      <div className="skeleton" style={{ width: '70%' }} />
    </div>
  );
}
