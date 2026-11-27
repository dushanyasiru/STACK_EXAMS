import { NavLink, Route, Routes } from 'react-router-dom';
import { BarChart3, FileText, GraduationCap, Users } from 'lucide-react';
import { AppShell } from '../../components/AppShell';
import PapersList from './PapersList';
import PaperForm from './PaperForm';
import PaperQuestions from './PaperQuestions';
import PaperAnalytics from './PaperAnalytics';
import TeacherOverview from './TeacherOverview';
import People from './People';
import StudentAnalysis from './StudentAnalysis';

export default function TeacherDashboard() {
  return (
    <AppShell>
      <nav className="tab-nav">
        <NavLink to="/teacher" end><FileText size={16} /> Papers</NavLink>
        <NavLink to="/teacher/people"><Users size={16} /> People</NavLink>
        <NavLink to="/teacher/analytics"><BarChart3 size={16} /> Analytics</NavLink>
        <NavLink to="/teacher/students"><GraduationCap size={16} /> Students</NavLink>
      </nav>
      <Routes>
        <Route index element={<PapersList />} />
        <Route path="papers/new" element={<PaperForm />} />
        <Route path="papers/:id/edit" element={<PaperForm />} />
        <Route path="papers/:id/questions" element={<PaperQuestions />} />
        <Route path="papers/:id/analytics" element={<PaperAnalytics />} />
        <Route path="analytics" element={<TeacherOverview />} />
        <Route path="people" element={<People />} />
        <Route path="students" element={<StudentAnalysis />} />
      </Routes>
    </AppShell>
  );
}
