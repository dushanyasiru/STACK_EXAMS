import { toneFor } from './StatTile';

/** Slim progress bar coloured by score band (green >= 75, amber >= 50, red below). */
export function ScoreBar({ value, label = true }) {
  const pct = Math.max(0, Math.min(100, Number(value) || 0));
  return (
    <div className="score-bar">
      <div className="score-bar-track"><div className={`score-bar-fill tone-${toneFor(pct)}`} style={{ width: `${pct}%` }} /></div>
      {label && <span className="score-bar-num">{pct}%</span>}
    </div>
  );
}
