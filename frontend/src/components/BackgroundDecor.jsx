/** Purely decorative blurred blobs + dot-grid texture, rendered behind the page content.
 *  role picks the accent hues ('teacher' | 'student'); omit for the login screen's default blue/violet. */
export function BackgroundDecor({ role }) {
  return (
    <div className={`bg-decor${role ? ` role-${role.toLowerCase()}` : ''}`} aria-hidden="true">
      <span className="blob blob-1" />
      <span className="blob blob-2" />
      <span className="blob blob-3" />
      <span className="blob blob-4" />
    </div>
  );
}
