import { useEffect, useMemo, useState } from 'react';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';
import { StatTile } from '../../components/StatTile';

const STATUS_LABEL = {
  IN_PROGRESS: 'In progress',
  SUBMITTED: 'Submitted',
  AUTO_SUBMITTED: 'Auto-submitted',
};

export default function StudentAnalysis() {
  const [students, setStudents] = useState(null);
  const [search, setSearch] = useState('');
  const [selectedId, setSelectedId] = useState('');
  const [data, setData] = useState(null);
  const [loadingData, setLoadingData] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/auth/users')
      .then((users) => setStudents(users.filter((u) => u.role === 'STUDENT')))
      .catch((e) => setError(e.message));
  }, []);

  const filteredStudents = useMemo(() => {
    if (!students) return [];
    const q = search.trim().toLowerCase();
    if (!q) return students;
    return students.filter((s) => s.fullName.toLowerCase().includes(q) || s.email.toLowerCase().includes(q));
  }, [students, search]);

  useEffect(() => {
    if (!selectedId) { setData(null); return; }
    setLoadingData(true);
    setError('');
    api.get(`/teacher/students/${selectedId}/analysis`)
      .then(setData)
      .catch((e) => setError(e.message))
      .finally(() => setLoadingData(false));
  }, [selectedId]);

  return (
    <div>
      <h2>Student-wise Analysis</h2>
      <p className="text-muted">Pick a student to see every paper of yours they've touched, their result on each, and their overall best.</p>

      {error && <div className="auth-error">{error}</div>}

      <section className="card">
        <div className="form-row">
          <div>
            <label>Search students</label>
            <input
              type="text"
              placeholder="Filter by name or email…"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </div>
          <div>
            <label>Student</label>
            <select value={selectedId} onChange={(e) => setSelectedId(e.target.value)}>
              <option value="">
                {!students ? 'Loading…' : `Select a student (${filteredStudents.length})`}
              </option>
              {filteredStudents.map((s) => (
                <option key={s.id} value={s.id}>{s.fullName} — {s.email} (Grade {s.grade})</option>
              ))}
            </select>
          </div>
        </div>
      </section>

      {loadingData && <Loading />}

      {data && !loadingData && (
        <>
          <section className="card">
            <h3>{data.studentName}</h3>
            <p className="text-muted">{data.email} · Grade {data.grade}</p>
            <div className="stat-tile-row">
              <StatTile label="Papers attempted" value={data.papersAttempted} />
              <StatTile label="Average mark" value={data.papersAttempted ? `${data.averagePercentage}%` : '—'} />
              <StatTile label="Highest mark" value={data.papersAttempted ? `${data.highestPercentage}%` : '—'} />
            </div>
          </section>

          <section className="card">
            <h3>Papers</h3>
            {data.papers.length === 0 ? (
              <p className="text-muted">This student hasn't attempted any of your papers yet.</p>
            ) : (
              <div className="table-wrap"><table className="data-table">
                <thead>
                  <tr>
                    <th>Paper</th>
                    <th>Subject / Unit</th>
                    <th>Status</th>
                    <th>Score</th>
                    <th>Mark</th>
                    <th>Result</th>
                    <th>Submitted</th>
                  </tr>
                </thead>
                <tbody>
                  {data.papers.map((p) => (
                    <tr key={p.paperId}>
                      <td>{p.paperTitle}</td>
                      <td>{p.subject}{p.unit ? ` — ${p.unit}` : ''}</td>
                      <td>
                        <span className={`status-badge ${p.status === 'IN_PROGRESS' ? 'status-draft' : 'status-published'}`}>
                          {STATUS_LABEL[p.status] || p.status}
                        </span>
                      </td>
                      <td>{p.totalMarks != null ? `${p.totalMarks}/${p.maxMarks}` : '—'}</td>
                      <td>{p.percentage != null ? `${p.percentage}%` : '—'}</td>
                      <td>
                        {p.passed == null ? '—' : (
                          <span className={`status-badge ${p.passed ? 'status-published' : 'status-draft'}`}>
                            {p.grade ? `${p.grade} · ` : ''}{p.passed ? 'Pass' : 'Fail'}
                          </span>
                        )}
                      </td>
                      <td>{p.submittedAt ? new Date(p.submittedAt).toLocaleDateString() : '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table></div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
