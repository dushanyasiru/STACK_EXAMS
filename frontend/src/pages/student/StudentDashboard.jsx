import { NavLink, Route, Routes } from 'react-router-dom';
import { BarChart3, BookOpen, History } from 'lucide-react';
import { AppShell } from '../../components/AppShell';
import PapersList from './PapersList';
import Instructions from './Instructions';
import ExamRunner from './ExamRunner';
import ResultPage from './ResultPage';
import ResultHistory from './ResultHistory';
import AnalyticsDashboard from './AnalyticsDashboard';

export default function StudentDashboard() {
  return (
    <AppShell>
      <Routes>
        <Route path="attempts/:attemptId" element={<ExamRunner />} />
        <Route path="*" element={
          <>
            <nav className="tab-nav">
              <NavLink to="/student" end><BookOpen size={16} /> Available Papers</NavLink>
              <NavLink to="/student/results"><History size={16} /> Result History</NavLink>
              <NavLink to="/student/analytics"><BarChart3 size={16} /> Analytics</NavLink>
            </nav>
            <Routes>
              <Route index element={<PapersList />} />
              <Route path="papers/:paperId/instructions" element={<Instructions />} />
              <Route path="attempts/:attemptId/result" element={<ResultPage />} />
              <Route path="results" element={<ResultHistory />} />
              <Route path="analytics" element={<AnalyticsDashboard />} />
            </Routes>
          </>
        } />
      </Routes>
    </AppShell>
  );
}
