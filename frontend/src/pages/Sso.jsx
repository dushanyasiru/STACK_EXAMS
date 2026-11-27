import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { CheckCircle2, CircleAlert, Sparkles } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import logo from '../assets/logo.jpg';

const MIN_SHOW_MS = 2400; // keep the welcome screen up long enough to read, even when the server answers instantly
const wait = (ms) => new Promise((r) => setTimeout(r, ms));

/** Landing page for the LMS "Exams" button: shows a welcome screen while it trades the hand-off pass for a session. */
export default function Sso() {
  const { ssoLogin } = useAuth();
  const navigate = useNavigate();
  const [phase, setPhase] = useState('working'); // working -> welcome -> (navigate) | error
  const [name, setName] = useState('');
  const [error, setError] = useState('');
  const started = useRef(false); // React StrictMode runs effects twice in dev; the pass is single-use

  useEffect(() => {
    if (started.current) return;
    started.current = true;
    const token = new URLSearchParams(window.location.hash.replace(/^#/, '')).get('token');
    window.history.replaceState(null, '', window.location.pathname); // keep the pass out of the address bar
    if (!token) {
      setError('This sign-in link is incomplete. Go back to the LMS and click Exams again.');
      setPhase('error');
      return;
    }
    (async () => {
      try {
        const [user] = await Promise.all([ssoLogin(token), wait(MIN_SHOW_MS)]);
        setName(user.fullName || user.name || '');
        setPhase('welcome');
        await wait(1100);
        navigate(user.role === 'TEACHER' ? '/teacher' : '/student', { replace: true });
      } catch (e) {
        setError(e.message);
        setPhase('error');
      }
    })();
  }, []);

  const first = name.trim().split(/\s+/)[0];

  return (
    <div className="sso-page role-student">
      <div className="sso-card" role="status" aria-live="polite">
        <img src={logo} alt="Stack ICT Academy" className="sso-logo" />

        {phase === 'error' ? (
          <>
            <CircleAlert size={44} className="sso-icon sso-icon-bad" />
            <h2>Couldn't sign you in</h2>
            <p className="auth-error">{error}</p>
            <Link className="sso-link" to="/login">Sign in with your password instead</Link>
          </>
        ) : phase === 'welcome' ? (
          <>
            <CheckCircle2 size={48} className="sso-icon sso-icon-ok" />
            <h2>Welcome{first ? `, ${first}` : ''}!</h2>
            <p>You're signed in. Opening your exam portal…</p>
            <div className="sso-bar"><i className="done" /></div>
          </>
        ) : (
          <>
            <div className="sso-spinner" aria-hidden="true" />
            <h2>Online Exam Portal</h2>
            <p>Signing you in from your LMS account…</p>
            <ul className="sso-steps">
              <li><Sparkles size={15} /> Verifying your account</li>
              <li><Sparkles size={15} /> Preparing your papers</li>
              <li><Sparkles size={15} /> Almost there</li>
            </ul>
            <div className="sso-bar"><i /></div>
          </>
        )}
      </div>
    </div>
  );
}
