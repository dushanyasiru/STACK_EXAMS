import { useState } from 'react';

function parseTable(json) {
  if (!json) return null;
  try {
    const rows = JSON.parse(json);
    return Array.isArray(rows) && rows.length ? rows : null;
  } catch {
    return null;
  }
}

/** Renders a question stem: text, then its figure (click to enlarge), then its data table.
 *  `compact` shows only two lines of text with a small tag when a figure/table is attached (teacher lists). */
export function QuestionBody({ text, image, table, compact = false }) {
  const [zoom, setZoom] = useState(false);
  const rows = parseTable(table);

  return (
    <div className={`qbody${compact ? ' qbody-compact' : ''}`}>
      <div className="qbody-text">{text}</div>
      {image && (
        <figure className="qbody-figure">
          <img src={image} alt="Question figure" onClick={() => setZoom(true)} />
        </figure>
      )}
      {rows && (
        <div className="qbody-table-wrap">
          <table className="qbody-table">
            <tbody>
              {rows.map((r, i) => (
                <tr key={i}>{r.map((c, j) => <td key={j}>{c}</td>)}</tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {compact && (image || rows) && (
        <span className="qbody-tag">{[image && '🖼 figure', rows && '▦ table'].filter(Boolean).join(' · ')}</span>
      )}
      {zoom && (
        <div className="lightbox" onClick={() => setZoom(false)}>
          <img src={image} alt="Question figure enlarged" />
        </div>
      )}
    </div>
  );
}
