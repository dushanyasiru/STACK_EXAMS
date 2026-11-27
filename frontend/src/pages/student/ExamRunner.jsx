import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';
import { QuestionBody } from '../../components/QuestionBody';
import { Modal } from '../../components/Modal';

function storageKey(attemptId) {
  return `exams_attempt_${attemptId}`;
}

function loadLocalAnswers(attemptId) {
  try {
    return JSON.parse(localStorage.getItem(storageKey(attemptId))) || {};
  } catch {
    return {};
  }
}

function saveLocalAnswers(attemptId, answers) {
  localStorage.setItem(storageKey(attemptId), JSON.stringify(answers));
}

function formatTime(totalSeconds) {
  const s = Math.max(0, Math.floor(totalSeconds));
  const m = Math.floor(s / 60);
  const sec = s % 60;
  return `${String(m).padStart(2, '0')}:${String(sec).padStart(2, '0')}`;
}

export default function ExamRunner() {
  const { attemptId } = useParams();
  const navigate = useNavigate();

  const [attempt, setAttempt] = useState(null);
  const [answers, setAnswers] = useState({}); // questionId -> { selectedOption, flagged }
  const [index, setIndex] = useState(0);
  const [remainingMs, setRemainingMs] = useState(null);
  const [error, setError] = useState('');
  const [showConfirm, setShowConfirm] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  const pendingRef = useRef(new Set());
  const deadlineRef = useRef(null);
  const submittedRef = useRef(false);

  useEffect(() => {
    api.get(`/student/attempts/${attemptId}`).then((data) => {
      if (data.status !== 'IN_PROGRESS') {
        navigate(`/student/attempts/${attemptId}/result`, { replace: true });
        return;
      }
      const serverAnswers = {};
      data.questions.forEach((q) => {
        serverAnswers[q.questionId] = { selectedOption: q.selectedOption, flagged: q.flagged };
      });
      const local = loadLocalAnswers(attemptId);
      const merged = { ...serverAnswers, ...local };

      setAttempt(data);
      setAnswers(merged);
      deadlineRef.current = new Date(data.deadlineAt).getTime();
      setRemainingMs(deadlineRef.current - Date.now());
      Object.keys(local).forEach((qid) => pendingRef.current.add(Number(qid)));
    }).catch((e) => setError(e.message));
  }, [attemptId, navigate]);

  const doSubmit = useCallback(async () => {
    if (submittedRef.current) return;
    submittedRef.current = true;
    setSubmitting(true);
    try {
      await api.post(`/student/attempts/${attemptId}/submit`);
    } catch {
      // even if this fails client-side, the server's lazy-expiry will finalize it on next load
    }
    localStorage.removeItem(storageKey(attemptId));
    navigate(`/student/attempts/${attemptId}/result`, { replace: true });
  }, [attemptId, navigate]);

  const flushPending = useCallback(() => {
    const ids = Array.from(pendingRef.current);
    ids.forEach((qid) => {
      const a = answers[qid];
      if (!a) return;
      api.put(`/student/attempts/${attemptId}/answers/${qid}`, {
        selectedOption: a.selectedOption || null,
        flagged: !!a.flagged,
      }).then(() => {
        pendingRef.current.delete(qid);
      }).catch(() => {
        // stays pending, will retry on the next sweep
      });
    });
  }, [answers, attemptId]);

  // Countdown + periodic pending-sync retry + auto-submit at zero.
  useEffect(() => {
    if (!attempt) return;
    let tick = 0;
    const timer = setInterval(() => {
      const remaining = deadlineRef.current - Date.now();
      setRemainingMs(remaining);
      tick++;
      if (tick % 5 === 0) flushPending();
      if (remaining <= 0) {
        clearInterval(timer);
        doSubmit();
      }
    }, 1000);
    return () => clearInterval(timer);
  }, [attempt, flushPending, doSubmit]);

  function selectOption(questionId, option) {
    setAnswers((prev) => {
      const next = { ...prev, [questionId]: { ...prev[questionId], selectedOption: option } };
      saveLocalAnswers(attemptId, next);
      return next;
    });
    pendingRef.current.add(questionId);
    api.put(`/student/attempts/${attemptId}/answers/${questionId}`, { selectedOption: option, flagged: !!answers[questionId]?.flagged })
      .then(() => pendingRef.current.delete(questionId))
      .catch(() => {});
  }

  function toggleFlag(questionId) {
    setAnswers((prev) => {
      const flagged = !prev[questionId]?.flagged;
      const next = { ...prev, [questionId]: { ...prev[questionId], flagged } };
      saveLocalAnswers(attemptId, next);
      pendingRef.current.add(questionId);
      api.put(`/student/attempts/${attemptId}/answers/${questionId}`, { selectedOption: next[questionId]?.selectedOption || null, flagged })
        .then(() => pendingRef.current.delete(questionId))
        .catch(() => {});
      return next;
    });
  }

  const answeredCount = useMemo(() => Object.values(answers).filter((a) => a?.selectedOption).length, [answers]);

  if (error) return <div className="auth-error">{error}</div>;
  if (!attempt) return <Loading />;

  const q = attempt.questions[index];
  const current = answers[q.questionId] || {};
  const total = attempt.questions.length;
  const low = remainingMs !== null && remainingMs < 5 * 60 * 1000;

  // Must answer to advance: the furthest a student may navigate is the first
  // unanswered question - everything before it is already answered (radios can't
  // be un-selected, so this frontier only ever moves forward). Going back to review
  // or change an earlier answer is always allowed.
  const firstUnansweredIndex = attempt.questions.findIndex((qq) => !answers[qq.questionId]?.selectedOption);
  const maxUnlockedIndex = firstUnansweredIndex === -1 ? total - 1 : firstUnansweredIndex;
  const canAdvance = !!current.selectedOption;

  return (
    <div className="exam-runner">
      <div className="exam-topbar">
        <div className="progress-text">Question {index + 1} of {total}</div>
        <div className={`timer ${low ? 'timer-low' : ''}`}>{formatTime((remainingMs ?? 0) / 1000)} remaining</div>
      </div>
      <div className="progress-bar-track">
        <div className="progress-bar-fill" style={{ width: `${((index + 1) / total) * 100}%` }} />
      </div>

      <div className="question-nav">
        {attempt.questions.map((qq, i) => {
          const a = answers[qq.questionId] || {};
          let cls = 'q-dot';
          if (a.flagged) cls += ' q-dot-flagged';
          else if (a.selectedOption) cls += ' q-dot-answered';
          if (i === index) cls += ' q-dot-current';
          const locked = i > maxUnlockedIndex;
          if (locked) cls += ' q-dot-locked';
          return (
            <button key={qq.questionId} className={cls} onClick={() => setIndex(i)} disabled={locked}
                    title={locked ? 'Answer the current question first' : undefined}>
              {i + 1}
            </button>
          );
        })}
      </div>

      <div className="question-card">
        <div className="question-card-header">
          <h3 className="qbody"><QuestionBody text={q.questionText} image={q.questionImage} table={q.questionTable} /></h3>
          <button className={`flag-button ${current.flagged ? 'flag-active' : ''}`} onClick={() => toggleFlag(q.questionId)}>
            {current.flagged ? '⚑ Flagged' : '⚐ Flag'}
          </button>
        </div>
        <div className="options-list">
          {['A', 'B', 'C', 'D'].map((opt) => (
            <label key={opt} className={`option-row ${current.selectedOption === opt ? 'option-selected' : ''}`}>
              <input type="radio" name={`q-${q.questionId}`} checked={current.selectedOption === opt}
                     onChange={() => selectOption(q.questionId, opt)} />
              <span className="option-letter">{opt}</span>
              <span>{q[`option${opt}`]}</span>
            </label>
          ))}
        </div>
      </div>

      <div className="exam-nav-actions">
        <button className="secondary" disabled={index === 0} onClick={() => setIndex((i) => i - 1)}>Previous</button>
        <span className="text-muted">
          {answeredCount} of {total} answered
          {!canAdvance && <span className="advance-hint"> — select an answer to continue</span>}
        </span>
        {index < total - 1 ? (
          <button onClick={() => setIndex((i) => i + 1)} disabled={!canAdvance}>Next</button>
        ) : (
          <button onClick={() => setShowConfirm(true)} disabled={!canAdvance}>Review & Submit</button>
        )}
      </div>

      {showConfirm && (
        <Modal icon="📝" title="Submit exam?" confirmLabel="Submit" cancelLabel="Keep working"
               busy={submitting} onConfirm={doSubmit} onCancel={() => setShowConfirm(false)}>
          You've answered {answeredCount} of {total} questions. Once submitted, you cannot make further changes.
        </Modal>
      )}
    </div>
  );
}
