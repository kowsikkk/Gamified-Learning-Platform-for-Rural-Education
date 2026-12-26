import { Suspense, lazy } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import { BackendReadinessProvider } from './context/BackendReadinessContext';
import PrivateRoute from './auth/PrivateRoute';
import Navbar from './components/Navbar';
import BackendStatusBanner from './components/BackendStatusBanner';
import OfflineStatusBar from './components/OfflineStatusBar';

import Login from './pages/Login';
import Register from './pages/Register';
import ActivateParent from './pages/ActivateParent';
import VerifyCertificate from './pages/VerifyCertificate';

// Route-based code splitting for low-bandwidth rural networks
const StudentDashboard     = lazy(() => import('./pages/student/StudentDashboard'));
const Courses              = lazy(() => import('./pages/student/Courses'));
const Lessons              = lazy(() => import('./pages/student/Lessons'));
const Quiz                 = lazy(() => import('./pages/student/Quiz'));
const Leaderboard          = lazy(() => import('./pages/student/Leaderboard'));
const Rewards              = lazy(() => import('./pages/student/Rewards'));
const LearningHistoryPage  = lazy(() => import('./pages/student/LearningHistoryPage'));

const TeacherDashboard     = lazy(() => import('./pages/teacher/TeacherDashboard'));
const TeacherCourses       = lazy(() => import('./pages/teacher/TeacherCourses'));
const CreateCourse         = lazy(() => import('./pages/teacher/CreateCourse'));
const CreateLesson         = lazy(() => import('./pages/teacher/CreateLesson'));
const CreateQuiz           = lazy(() => import('./pages/teacher/CreateQuiz'));
const TeacherStudents      = lazy(() => import('./pages/teacher/TeacherStudents'));

const ParentDashboard      = lazy(() => import('./pages/parent/ParentDashboard'));

const AdminDashboard       = lazy(() => import('./pages/admin/AdminDashboard'));
const AdminStudents        = lazy(() => import('./pages/admin/AdminStudents'));
const AdminTeachers        = lazy(() => import('./pages/admin/AdminTeachers'));
const AdminParents         = lazy(() => import('./pages/admin/AdminParents'));
const AdminCourses         = lazy(() => import('./pages/admin/AdminCourses'));
const AdminContent         = lazy(() => import('./pages/admin/AdminContent'));
const AdminGamification    = lazy(() => import('./pages/admin/AdminGamification'));
const AdminReports         = lazy(() => import('./pages/admin/AdminReports'));

const Layout = ({ children }) => (
  <>
    <Navbar />
    <Suspense fallback={<div className="loading">Loading...</div>}>
      {children}
    </Suspense>
  </>
);

function App() {
  return (
    <BackendReadinessProvider>
      <AuthProvider>
        <BrowserRouter>
          <OfflineStatusBar />
          <BackendStatusBanner />
          <Routes>
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
          <Route path="/activate-parent" element={<ActivateParent />} />
          <Route path="/verify-certificate/:certificateId" element={<VerifyCertificate />} />
          <Route path="/verify-certificate" element={<VerifyCertificate />} />

          {/* Student Routes */}
          <Route path="/student/dashboard" element={
            <PrivateRoute role="STUDENT"><Layout><StudentDashboard /></Layout></PrivateRoute>
          } />
          <Route path="/student/courses" element={
            <PrivateRoute role="STUDENT"><Layout><Courses /></Layout></PrivateRoute>
          } />
          <Route path="/student/lessons/:courseId" element={
            <PrivateRoute role="STUDENT"><Layout><Lessons /></Layout></PrivateRoute>
          } />
          <Route path="/student/quiz/:lessonId" element={
            <PrivateRoute role="STUDENT"><Layout><Quiz /></Layout></PrivateRoute>
          } />
          <Route path="/student/leaderboard" element={
            <PrivateRoute role="STUDENT"><Layout><Leaderboard /></Layout></PrivateRoute>
          } />
          <Route path="/student/rewards" element={
            <PrivateRoute role="STUDENT"><Layout><Rewards /></Layout></PrivateRoute>
          } />
          <Route path="/student/history" element={
            <PrivateRoute role="STUDENT"><Layout><LearningHistoryPage /></Layout></PrivateRoute>
          } />

          {/* Teacher Routes */}
          <Route path="/teacher/dashboard" element={
            <PrivateRoute role="TEACHER"><Layout><TeacherDashboard /></Layout></PrivateRoute>
          } />
          <Route path="/teacher/courses" element={
            <PrivateRoute role="TEACHER"><Layout><TeacherCourses /></Layout></PrivateRoute>
          } />
          <Route path="/teacher/create-course" element={
            <PrivateRoute role="TEACHER"><Layout><CreateCourse /></Layout></PrivateRoute>
          } />
          <Route path="/teacher/create-lesson" element={
            <PrivateRoute role="TEACHER"><Layout><CreateLesson /></Layout></PrivateRoute>
          } />
          <Route path="/teacher/create-quiz" element={
            <PrivateRoute role="TEACHER"><Layout><CreateQuiz /></Layout></PrivateRoute>
          } />
          <Route path="/teacher/students" element={
            <PrivateRoute role="TEACHER"><Layout><TeacherStudents /></Layout></PrivateRoute>
          } />

          {/* Parent Routes */}
          <Route path="/parent/dashboard" element={
            <PrivateRoute role="PARENT"><Layout><ParentDashboard /></Layout></PrivateRoute>
          } />

          {/* Admin Routes */}
          <Route path="/admin/dashboard" element={
            <PrivateRoute role="ADMIN"><Layout><AdminDashboard /></Layout></PrivateRoute>
          } />
          <Route path="/admin/students" element={
            <PrivateRoute role="ADMIN"><Layout><AdminStudents /></Layout></PrivateRoute>
          } />
          <Route path="/admin/teachers" element={
            <PrivateRoute role="ADMIN"><Layout><AdminTeachers /></Layout></PrivateRoute>
          } />
          <Route path="/admin/parents" element={
            <PrivateRoute role="ADMIN"><Layout><AdminParents /></Layout></PrivateRoute>
          } />
          <Route path="/admin/courses" element={
            <PrivateRoute role="ADMIN"><Layout><AdminCourses /></Layout></PrivateRoute>
          } />
          <Route path="/admin/content" element={
            <PrivateRoute role="ADMIN"><Layout><AdminContent /></Layout></PrivateRoute>
          } />
          <Route path="/admin/gamification" element={
            <PrivateRoute role="ADMIN"><Layout><AdminGamification /></Layout></PrivateRoute>
          } />
          <Route path="/admin/reports" element={
            <PrivateRoute role="ADMIN"><Layout><AdminReports /></Layout></PrivateRoute>
          } />

          <Route path="/" element={<Navigate to="/login" />} />
          <Route path="*" element={<Navigate to="/login" />} />
        </Routes>
        </BrowserRouter>
      </AuthProvider>
    </BackendReadinessProvider>
  );
}

export default App;
