import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import PrivateRoute from './auth/PrivateRoute';
import Navbar from './components/Navbar';

import Login from './pages/Login';
import Register from './pages/Register';

import StudentDashboard from './pages/student/StudentDashboard';
import Courses from './pages/student/Courses';
import Lessons from './pages/student/Lessons';
import Quiz from './pages/student/Quiz';
import Leaderboard from './pages/student/Leaderboard';
import Rewards from './pages/student/Rewards';

import TeacherDashboard from './pages/teacher/TeacherDashboard';
import TeacherCourses from './pages/teacher/TeacherCourses';
import CreateCourse from './pages/teacher/CreateCourse';
import CreateLesson from './pages/teacher/CreateLesson';
import CreateQuiz from './pages/teacher/CreateQuiz';
import TeacherStudents from './pages/teacher/TeacherStudents';

import ParentDashboard from './pages/parent/ParentDashboard';

import AdminDashboard from './pages/admin/AdminDashboard';
import AdminStudents from './pages/admin/AdminStudents';
import AdminTeachers from './pages/admin/AdminTeachers';
import AdminParents from './pages/admin/AdminParents';
import AdminCourses from './pages/admin/AdminCourses';
import AdminContent from './pages/admin/AdminContent';
import AdminGamification from './pages/admin/AdminGamification';
import AdminReports from './pages/admin/AdminReports';

import LearningHistoryPage from './pages/student/LearningHistoryPage';
import VerifyCertificate from './pages/VerifyCertificate';

const Layout = ({ children }) => (
  <>
    <Navbar />
    {children}
  </>
);

function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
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
  );
}

export default App;
