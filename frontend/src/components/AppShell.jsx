import { useAuth } from '../auth/AuthContext';
import { useNavigate } from 'react-router-dom';
import { BackgroundDecor } from './BackgroundDecor';
import { ThemeToggle } from '../theme/ThemeToggle';
import { LogOut } from 'lucide-react';
import stackIcon from '../assets/stack-icon.png';

export function AppShell({ children }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  function handleLogout() {
    logout();
    navigate('/login', { replace: true });
  }

  return (
    <div className={`app-shell${user?.role ? ` role-${user.role.toLowerCase()}` : ''}`}>
      <BackgroundDecor role={user?.role} />
      <header className="app-header">
        <div className="app-header-title">
          <img src={stackIcon} alt="" className="app-header-logo" />
          Stack Exams
        </div>
        <div className="app-header-user">
          <span>{user?.fullName} <span className="role-badge">{user?.role}</span></span>
          <ThemeToggle />
          <button className="link-button logout-btn" onClick={handleLogout}><LogOut size={16} /> Log out</button>
        </div>
      </header>
      <main className="app-main">{children}</main>
    </div>
  );
}
