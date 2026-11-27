import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';
import { QuestionBody } from '../../components/QuestionBody';

function formatDuration(totalSeconds) {
  if (totalSeconds == null) return '—';
  const m = Math.floor(totalSeconds / 60);
  const s = totalSeconds % 60;
  return `${m}m ${s}s`;
}

export default function ResultPage() {
  const { attemptId } = useParams();
  const navigate = useNavigate();
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get(`/student/attempts/${attemptId}/result`).then(setResult).catch((e) => setError(e.message));
  }, [attemptId]);

  if (error) return <div className="auth-error">{error}</div>;
  if (!result) return <Loading />;

  return (
    <div>
      <button className="link-button" onClick={() => navigate('/student')}>&larr; Back to papers</button>
      <h2>{result.paperTitle}</h2>

      <div className="result-summary">
        <div className={`result-hero ${result.passed ? 'result-pass' : 'result-fail'}`}>
          <div className="result-score">{result.totalMarks} / {result.maxMarks}</div>
          <div className="result-percentage">{result.percentage}%</div>
          <div className="result-grade">Grade {result.grade} · {result.passed ? 'PASS' : 'FAIL'}</div>
        </div>
        <div className="result-stats-grid">
          <div><span className="stat-value">{result.correctCount}</span><span className="stat-label">Correct</span></div>
          <div><span className="stat-value">{result.wrongCount}</span><span className="stat-label">Wrong</span></div>
          <div><span className="stat-value">{result.skippedCount}</span><span className="stat-label">Skipped</span></div>
          <div><span className="stat-value">{formatDuration(result.timeTakenSeconds)}</span><span className="stat-label">Time Taken</span></div>
        </div>
      </div>

      <h3>Question Review</h3>
      <div className="review-list">
        {result.questions.map((q) => (
          <div key={q.orderIndex} className={`review-item ${q.correct === false ? 'review-wrong' : q.correct ? 'review-correct' : 'review-skipped'}`}>
            <div className="review-header">
              <span className="qbody"><QuestionBody text={`Q${q.orderIndex}. ${q.questionText}`} image={q.questionImage} table={q.questionTable} /></span>
              <span className="review-status">
                {q.correct === true ? '✓ Correct' : q.correct === false ? '✗ Wrong' : '— Skipped'}
              </span>
            </div>
            <div className="review-options">
              {['A', 'B', 'C', 'D'].map((opt) => {
                let cls = 'review-option';
                if (opt === q.correctOption) cls += ' review-option-correct';
                if (opt === q.selectedOption && opt !== q.correctOption) cls += ' review-option-selected-wrong';
                return <div key={opt} className={cls}><b>{opt}.</b> {q[`option${opt}`]}</div>;
              })}
            </div>
            {result.showExplanations && q.explanation && q.correct === false && (
              <div className="review-explanation"><b>Explanation:</b> {q.explanation}</div>
            )}
          </div>
        ))}
      </div>
    </div>
  );
}
