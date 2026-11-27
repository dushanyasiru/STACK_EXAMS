import { useEffect, useState } from 'react';
import { useAuth } from '../../auth/AuthContext';
import { api } from '../../api/client';
import { Loading } from '../../components/Loading';

const EMPTY_STUDENT = { email: '', fullName: '', password: '', grade: 10 };
const EMPTY_TEACHER = { email: '', fullName: '', password: '' };

export default function People() {
  const { user: me } = useAuth();
  const [users, setUsers] = useState(null);
  const [error, setError] = useState('');
  const [info, setInfo] = useState('');

  const [student, setStudent] = useState(EMPTY_STUDENT);
  const [teacher, setTeacher] = useState(EMPTY_TEACHER);
  const [savingStudent, setSavingStudent] = useState(false);
  const [savingTeacher, setSavingTeacher] = useState(false);
  const [editingStudentId, setEditingStudentId] = useState(null);
  const [editingTeacherId, setEditingTeacherId] = useState(null);

  function reload() {
    api.get('/auth/users').then(setUsers).catch((e) => setError(e.message));
  }

  useEffect(reload, []);

  function editStudent(u) {
    setError(''); setInfo('');
    setEditingStudentId(u.id);
    setStudent({ email: u.email, fullName: u.fullName, password: '', grade: u.grade });
  }

  function cancelEditStudent() {
    setEditingStudentId(null);
    setStudent(EMPTY_STUDENT);
  }

  function editTeacher(u) {
    setError(''); setInfo('');
    setEditingTeacherId(u.id);
    setTeacher({ email: u.email, fullName: u.fullName, password: '' });
  }

  function cancelEditTeacher() {
    setEditingTeacherId(null);
    setTeacher(EMPTY_TEACHER);
  }

  async function saveStudent(e) {
    e.preventDefault();
    setError(''); setInfo('');
    setSavingStudent(true);
    try {
      const payload = {
        email: student.email.trim(),
        fullName: student.fullName.trim(),
        password: student.password,
        grade: Number(student.grade),
      };
      const saved = editingStudentId
        ? await api.put(`/auth/students/${editingStudentId}`, payload)
        : await api.post('/auth/students', payload);
      setInfo(editingStudentId
        ? `Student ${saved.fullName} updated.`
        : `Student account created for ${saved.fullName} (${saved.email}).`);
      setStudent(EMPTY_STUDENT);
      setEditingStudentId(null);
      reload();
    } catch (err) {
      setError(err.message);
    } finally {
      setSavingStudent(false);
    }
  }

  async function saveTeacher(e) {
    e.preventDefault();
    setError(''); setInfo('');
    setSavingTeacher(true);
    try {
      const payload = {
        email: teacher.email.trim(),
        fullName: teacher.fullName.trim(),
        password: teacher.password,
      };
      const saved = editingTeacherId
        ? await api.put(`/auth/teachers/${editingTeacherId}`, payload)
        : await api.post('/auth/teachers', payload);
      setInfo(editingTeacherId
        ? `Teacher ${saved.fullName} updated.`
        : `Teacher account created for ${saved.fullName} (${saved.email}).`);
      setTeacher(EMPTY_TEACHER);
      setEditingTeacherId(null);
      reload();
    } catch (err) {
      setError(err.message);
    } finally {
      setSavingTeacher(false);
    }
  }

  async function removeUser(u) {
    const warning = u.role === 'STUDENT'
      ? `Delete ${u.fullName} (${u.email})? This also permanently deletes all of their exam attempts and results. This cannot be undone.`
      : `Delete ${u.fullName} (${u.email})? This cannot be undone.`;
    if (!confirm(warning)) return;
    setError(''); setInfo('');
    try {
      await api.del(`/auth/users/${u.id}`);
      if (editingStudentId === u.id) cancelEditStudent();
      if (editingTeacherId === u.id) cancelEditTeacher();
      reload();
    } catch (err) {
      setError(err.message);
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
          <h3>{editingStudentId ? 'Edit student' : 'Add a student'}</h3>
          <form onSubmit={saveStudent} className="card-form">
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
                <label>{editingStudentId ? 'New password (leave blank to keep current)' : 'Temporary password'}</label>
                <input type="text" value={student.password} onChange={(e) => setStudent((s) => ({ ...s, password: e.target.value }))} required={!editingStudentId} />
              </div>
            </div>
            <div className="form-actions">
              <button type="submit" disabled={savingStudent}>
                {savingStudent ? 'Saving…' : editingStudentId ? 'Save student' : 'Create student'}
              </button>
              {editingStudentId && (
                <button type="button" className="link-button" onClick={cancelEditStudent}>Cancel</button>
              )}
            </div>
          </form>
        </section>

        <section className="card">
          <h3>{editingTeacherId ? 'Edit teacher' : 'Add a teacher'}</h3>
          <form onSubmit={saveTeacher} className="card-form">
            <label>Full name</label>
            <input value={teacher.fullName} onChange={(e) => setTeacher((t) => ({ ...t, fullName: e.target.value }))} required />
            <label>Email</label>
            <input type="email" value={teacher.email} onChange={(e) => setTeacher((t) => ({ ...t, email: e.target.value }))} required />
            <label>{editingTeacherId ? 'New password (leave blank to keep current)' : 'Temporary password'}</label>
            <input type="text" value={teacher.password} onChange={(e) => setTeacher((t) => ({ ...t, password: e.target.value }))} required={!editingTeacherId} />
            <div className="form-actions">
              <button type="submit" disabled={savingTeacher}>
                {savingTeacher ? 'Saving…' : editingTeacherId ? 'Save teacher' : 'Create teacher'}
              </button>
              {editingTeacherId && (
                <button type="button" className="link-button" onClick={cancelEditTeacher}>Cancel</button>
              )}
            </div>
          </form>
        </section>
      </div>

      <section className="card">
        <h3>Teachers ({teachers.length})</h3>
        {!users ? <Loading /> : (
          <div className="table-wrap"><table className="data-table">
            <thead><tr><th>Name</th><th>Email</th><th></th></tr></thead>
            <tbody>
              {teachers.map((u) => (
                <tr key={u.id}>
                  <td>{u.fullName}</td>
                  <td>{u.email}</td>
                  <td className="row-actions">
                    <button className="link-button" onClick={() => editTeacher(u)}>Edit</button>
                    {u.id !== me?.id && (
                      <button className="link-button danger" onClick={() => removeUser(u)}>Delete</button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table></div>
        )}
      </section>

      <section className="card">
        <h3>Students ({students.length})</h3>
        {!users ? <Loading /> : students.length === 0 ? (
          <p className="text-muted">No students yet.</p>
        ) : (
          <div className="table-wrap"><table className="data-table">
            <thead><tr><th>Name</th><th>Email</th><th>Grade</th><th></th></tr></thead>
            <tbody>
              {students.map((u) => (
                <tr key={u.id}>
                  <td>{u.fullName}</td>
                  <td>{u.email}</td>
                  <td>{u.grade}</td>
                  <td className="row-actions">
                    <button className="link-button" onClick={() => editStudent(u)}>Edit</button>
                    <button className="link-button danger" onClick={() => removeUser(u)}>Delete</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table></div>
        )}
      </section>
    </div>
  );
}
