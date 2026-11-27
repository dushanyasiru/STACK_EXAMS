import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';

export default function Instructions() {
  const { paperId } = useParams();
  const navigate = useNavigate();
  const [paper, setPaper] = useState(null);
  const [error, setError] = useState('');
  const [starting, setStarting] = useState(false);

  useEffect(() => {
    api.get('/student/papers').then((papers) => {
      const p = papers.find((x) => String(x.id) === paperId);
      if (!p) { setError('Paper not found'); return; }
      if (p.myAttemptStatus === 'IN_PROGRESS') {
        // Already in progress - resume it instead of showing instructions again.
        navigate(`/student/attempts/${p.myAttemptId}`, { replace: true });
        return;
      }
      // No attempt yet, or a finished attempt (any finished attempt can be restarted): show
      // instructions so they can begin. The PapersList "Restart" button already confirmed with
      // the student that this erases their current result before sending them here.
      setPaper(p);
    }).catch((e) => setError(e.message));
  }, [paperId, navigate]);

  async function begin() {
    setError('');
    setStarting(true);
    try {
      const attempt = await api.post(`/student/papers/${paperId}/attempts`);
      navigate(`/student/attempts/${attempt.id}`, { replace: true });
    } catch (e) {
      setError(e.message);
      setStarting(false);
    }
  }

  if (error) return <div className="auth-error">{error}</div>;
  if (!paper) return <Loading />;

  return (
    <div className="instructions-card">
      <h2>{paper.title}</h2>
      <p className="text-muted">{paper.description}</p>

      <div className="instructions-stats">
        <div><span className="stat-value">{paper.durationMinutes}</span><span className="stat-label">Minutes</span></div>
        <div><span className="stat-value">{paper.numQuestions}</span><span className="stat-label">Questions</span></div>
        <div><span className="stat-value">{paper.passingMarkPercent}%</span><span className="stat-label">Passing Mark</span></div>
      </div>

      {paper.myCanRetake && (
        <div className="auth-info">
          You've already completed this paper. Starting again replaces your current result with
          this new attempt.
        </div>
      )}

      <div className="warning-box">
        Once you begin, the timer starts immediately and <strong>cannot be paused</strong>.
        If you close or reload the page, your progress is saved automatically and the timer keeps running.
        When time reaches zero, the exam is submitted automatically with whatever answers you've given.
      </div>

      <button onClick={begin} disabled={starting}>
        {starting ? 'Starting…' : paper.myCanRetake ? 'Restart Exam' : 'Begin Exam'}
      </button>
    </div>
  );
}
