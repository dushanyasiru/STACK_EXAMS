import { useAuth } from '../auth/AuthContext';
import { useNavigate } from 'react-router-dom';

export function AppShell({ children }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  function handleLogout() {
    logout();
    navigate('/login', { replace: true });
  }

  return (
    <div className="app-shell">
      <header className="app-header">
        <div className="app-header-title">Stack Exams</div>
        <div className="app-header-user">
          <span>{user?.fullName} <span className="role-badge">{user?.role}</span></span>
          <button className="link-button" onClick={handleLogout}>Log out</button>
        </div>
      </header>
      <main className="app-main">{children}</main>
    </div>
  );
}
