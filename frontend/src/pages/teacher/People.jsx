import { useEffect, useState } from 'react';
import { api } from '../../api/client';

const EMPTY_STUDENT = { email: '', fullName: '', password: '', grade: 10 };
const EMPTY_TEACHER = { email: '', fullName: '', password: '' };

export default function People() {
  const [users, setUsers] = useState(null);
  const [error, setError] = useState('');
  const [info, setInfo] = useState('');

  const [student, setStudent] = useState(EMPTY_STUDENT);
  const [teacher, setTeacher] = useState(EMPTY_TEACHER);
  const [savingStudent, setSavingStudent] = useState(false);
  const [savingTeacher, setSavingTeacher] = useState(false);

  function reload() {
    api.get('/auth/users').then(setUsers).catch((e) => setError(e.message));
  }

  useEffect(reload, []);

  async function addStudent(e) {
    e.preventDefault();
    setError(''); setInfo('');
    setSavingStudent(true);
    try {
      const created = await api.post('/auth/students', {
        email: student.email.trim(),
        fullName: student.fullName.trim(),
        password: student.password,
        grade: Number(student.grade),
      });
      setInfo(`Student account created for ${created.fullName} (${created.email}).`);
      setStudent(EMPTY_STUDENT);
      reload();
    } catch (err) {
      setError(err.message);
    } finally {
      setSavingStudent(false);
    }
  }

  async function addTeacher(e) {
    e.preventDefault();
    setError(''); setInfo('');
    setSavingTeacher(true);
    try {
      const created = await api.post('/auth/teachers', {
        email: teacher.email.trim(),
        fullName: teacher.fullName.trim(),
        password: teacher.password,
      });
      setInfo(`Teacher account created for ${created.fullName} (${created.email}).`);
      setTeacher(EMPTY_TEACHER);
      reload();
    } catch (err) {
      setError(err.message);
    } finally {
      setSavingTeacher(false);
    }
  }

  const students = (users || []).filter((u) => u.role === 'STUDENT');
  const teachers = (users || []).filter((u) => u.role === 'TEACHER');

  return (
    <div>
      <h2>People</h2>
      <p className="text-muted">Create login accounts for your students and for other teachers.</p>

      {error && <div className="auth-error">{error}</div>}
      {info && <div className="auth-info">{info}</div>}

      <div className="people-forms">
        <section className="card">
          <h3>Add a student</h3>
          <form onSubmit={addStudent} className="card-form">
            <label>Full name</label>
            <input value={student.fullName} onChange={(e) => setStudent((s) => ({ ...s, fullName: e.target.value }))} required />
            <label>Email</label>
            <input type="email" value={student.email} onChange={(e) => setStudent((s) => ({ ...s, email: e.target.value }))} required />
            <div className="form-row">
              <div>
                <label>Grade</label>
                <select value={student.grade} onChange={(e) => setStudent((s) => ({ ...s, grade: e.target.value }))}>
                  <option value={10}>Grade 10</option>
                  <option value={11}>Grade 11</option>
                </select>
              </div>
              <div>
                <label>Temporary password</label>
                <input type="text" value={student.password} onChange={(e) => setStudent((s) => ({ ...s, password: e.target.value }))} required />
              </div>
            </div>
            <div className="form-actions">
              <button type="submit" disabled={savingStudent}>{savingStudent ? 'Creating…' : 'Create student'}</button>
            </div>
          </form>
        </section>

        <section className="card">
          <h3>Add a teacher</h3>
          <form onSubmit={addTeacher} className="card-form">
            <label>Full name</label>
            <input value={teacher.fullName} onChange={(e) => setTeacher((t) => ({ ...t, fullName: e.target.value }))} required />
            <label>Email</label>
            <input type="email" value={teacher.email} onChange={(e) => setTeacher((t) => ({ ...t, email: e.target.value }))} required />
            <label>Temporary password</label>
            <input type="text" value={teacher.password} onChange={(e) => setTeacher((t) => ({ ...t, password: e.target.value }))} required />
            <div className="form-actions">
              <button type="submit" disabled={savingTeacher}>{savingTeacher ? 'Creating…' : 'Create teacher'}</button>
            </div>
          </form>
        </section>
      </div>

      <section className="card">
        <h3>Teachers ({teachers.length})</h3>
        {!users ? <p>Loading…</p> : (
          <table className="data-table">
            <thead><tr><th>Name</th><th>Email</th></tr></thead>
            <tbody>
              {teachers.map((u) => (
                <tr key={u.id}><td>{u.fullName}</td><td>{u.email}</td></tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      <section className="card">
        <h3>Students ({students.length})</h3>
        {!users ? <p>Loading…</p> : students.length === 0 ? (
          <p className="text-muted">No students yet.</p>
        ) : (
          <table className="data-table">
            <thead><tr><th>Name</th><th>Email</th><th>Grade</th></tr></thead>
            <tbody>
              {students.map((u) => (
                <tr key={u.id}><td>{u.fullName}</td><td>{u.email}</td><td>{u.grade}</td></tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
    </div>
  );
}
