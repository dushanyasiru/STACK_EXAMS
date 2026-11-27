import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { BookOpen, ClipboardCheck, Eye, EyeOff, GraduationCap, LogIn, Timer } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import { BackgroundDecor } from '../components/BackgroundDecor';
import { ThemeToggle } from '../theme/ThemeToggle';
import teacherPhoto from '../assets/teacher.jpg';
import logo from '../assets/logo.jpg';

// Same contact details as the LMS home page.
const CONTACT_PHONE = '0703974113';
const WHATSAPP = 'https://wa.me/94703974113?text=' + encodeURIComponent("Hi, I'd like to know about the ICT classes.");

function WhatsAppIcon({ size = 26 }) {
  return (
    <svg viewBox="0 0 24 24" width={size} height={size} fill="currentColor" aria-hidden="true">
      <path d="M17.472 14.382c-.297-.149-1.758-.867-2.03-.967-.273-.099-.471-.148-.67.15-.197.297-.767.966-.94 1.164-.173.199-.347.223-.644.075-.297-.15-1.255-.463-2.39-1.475-.883-.788-1.48-1.761-1.653-2.059-.173-.297-.018-.458.13-.606.134-.133.298-.347.446-.52.149-.174.198-.298.298-.497.099-.198.05-.371-.025-.52-.075-.149-.669-1.612-.916-2.207-.242-.579-.487-.5-.669-.51-.173-.008-.371-.01-.57-.01-.198 0-.52.074-.792.372-.272.297-1.04 1.016-1.04 2.479 0 1.462 1.065 2.875 1.213 3.074.149.198 2.096 3.2 5.077 4.487.709.306 1.262.489 1.694.625.712.227 1.36.195 1.871.118.571-.085 1.758-.719 2.006-1.413.248-.694.248-1.289.173-1.413-.074-.124-.272-.198-.57-.347m-5.421 7.403h-.004a9.87 9.87 0 01-5.031-1.378l-.361-.214-3.741.982.998-3.648-.235-.374a9.86 9.86 0 01-1.51-5.26c.001-5.45 4.436-9.884 9.888-9.884 2.64 0 5.122 1.03 6.988 2.898a9.825 9.825 0 012.893 6.994c-.003 5.45-4.437 9.884-9.885 9.884m8.413-18.297A11.815 11.815 0 0012.05 0C5.495 0 .16 5.335.157 11.892c0 2.096.547 4.142 1.588 5.945L.057 24l6.305-1.654a11.882 11.882 0 005.683 1.448h.005c6.554 0 11.89-5.335 11.893-11.893a11.821 11.821 0 00-3.48-8.413z" />
    </svg>
  );
}

export default function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPw, setShowPw] = useState(false);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const user = await login(email.trim(), password);
      navigate(user.role === 'TEACHER' ? '/teacher' : '/student', { replace: true });
    } catch (err) {
      setError(err.message || 'Login failed');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="login-page">
      <BackgroundDecor />
      <ThemeToggle className="auth-theme-toggle" />

      <div className="login-grid">
        <section className="login-hero">
          <span className="badge">STACK ICT ACADEMY</span>
          <h1 className="hero-title login-title">Online <span className="accent">Exam</span> Portal</h1>
          <p className="login-tagline">Sit timed MCQ papers, get instant results and track your progress.</p>

          <div className="teacher-block">
            <p className="t-name">Dushan Samarawickrama</p>
            <p className="t-role">Senior Software Engineer</p>
            <p className="t-qual"><GraduationCap size={16} /> MSc in Advanced Software Engineering</p>
            <p className="t-qual"><GraduationCap size={16} /> BSc in Software Engineering</p>
          </div>

          <ul className="class-details">
            <li><span className="cd-icon"><GraduationCap size={20} /></span><div><b>Grade 6 – 11</b><span>Sinhala &amp; English medium classes</span></div></li>
            <li><span className="cd-icon"><BookOpen size={20} /></span><div><b>Notes &amp; past papers</b><span>Lecture notes, past &amp; model papers online</span></div></li>
            <li><span className="cd-icon"><Timer size={20} /></span><div><b>Timed online exams</b><span>MCQ papers with instant results and analytics</span></div></li>
            <li><span className="cd-icon"><ClipboardCheck size={20} /></span><div><b>Personal feedback</b><span>Assignments marked with feedback</span></div></li>
          </ul>

          <a className="wa-btn" href={WHATSAPP} target="_blank" rel="noopener noreferrer">
            <span className="wa-ico"><WhatsAppIcon /></span>
            <span className="wa-text"><span className="wa-label">Chat on WhatsApp</span><span className="wa-num">{CONTACT_PHONE}</span></span>
          </a>
        </section>

        <form className="login-card" onSubmit={handleSubmit}>
          <div className="login-photo">
            <img src={teacherPhoto} alt="Dushan Samarawickrama" />
            <div className="login-photo-cap"><b>Dushan Samarawickrama</b><span>Senior Software Engineer</span></div>
          </div>

          <div className="login-form">
            <img src={logo} alt="Stack ICT Academy" className="login-logo" />
            <h2>Welcome back</h2>
            <p className="auth-subtitle">Sign in to Stack Exams to continue</p>

            <label htmlFor="email">Email</label>
            <input id="email" type="email" value={email} onChange={(e) => setEmail(e.target.value)}
                   autoComplete="username" placeholder="you@example.com" required autoFocus />

            <label htmlFor="password">Password</label>
            <div className="pw-field">
              <input id="password" type={showPw ? 'text' : 'password'} value={password} onChange={(e) => setPassword(e.target.value)}
                     autoComplete="current-password" placeholder="Your password" required />
              <button type="button" className="pw-toggle" onClick={() => setShowPw((s) => !s)}
                      aria-label={showPw ? 'Hide password' : 'Show password'}>
                {showPw ? <EyeOff size={18} /> : <Eye size={18} />}
              </button>
            </div>

            {error && <div className="auth-error">{error}</div>}

            <button type="submit" className="login-submit" disabled={submitting}>
              <LogIn size={18} /> {submitting ? 'Signing in…' : 'Sign in'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
