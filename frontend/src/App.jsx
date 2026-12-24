import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router-dom';
import { lazy, Suspense } from 'react';
import Navbar from './components/Navbar';
const MarketingHome = lazy(() => import('./pages/MarketingHome'));
const Login = lazy(() => import('./pages/Login'));
const PasswordReset = lazy(() => import('./pages/PasswordReset'));
const PaymentSuccess = lazy(() => import('./pages/PaymentSuccess'));
const StudentDashboard = lazy(() => import('./pages/StudentDashboard'));
const AdminDashboard = lazy(() => import('./pages/AdminDashboard'));

function PageFallback() {
  return <div className="flex min-h-screen items-center justify-center text-gray-400">Loading...</div>;
}

function RoleRoute({ role, children }) {
  const user = JSON.parse(localStorage.getItem('user') || 'null');
  if (!user || user.role !== role) {
    return <Navigate to="/login" replace />;
  }
  return children;
}

function App() {
  return (
    <Router>
      <div className="min-h-screen bg-dark-bg">
        <Suspense fallback={<PageFallback />}>
        <Routes>
          <Route path="/" element={<><Navbar /><MarketingHome /><Footer /></>} />
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Login />} />
          <Route path="/forgot-password" element={<PasswordReset />} />
          <Route path="/reset-password" element={<PasswordReset />} />
          <Route path="/student" element={<PaymentSuccess />} />
          {/* eslint-disable-next-line jsx-a11y/aria-role */}
          <Route path="/student/dashboard" element={<RoleRoute role="STUDENT"><StudentDashboard /></RoleRoute>} />
          {/* eslint-disable-next-line jsx-a11y/aria-role */}
          <Route path="/admin/dashboard" element={<RoleRoute role="ADMIN"><AdminDashboard /></RoleRoute>} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
        </Suspense>
      </div>
    </Router>
  );
}

const Footer = () => (
  <footer className="border-t border-gray-800 bg-dark-card">
    <div className="mx-auto flex max-w-7xl flex-col gap-5 px-4 py-8 text-sm text-gray-400 sm:flex-row sm:items-center sm:justify-between sm:px-6 lg:px-8">
      <div>
        <p className="font-semibold text-white">FuturePath Applications</p>
        <p className="mt-1">Practical help for your next study application.</p>
      </div>
      <div className="flex flex-wrap gap-x-5 gap-y-2">
        <a className="hover:text-white" href="https://wa.me/27697570760">WhatsApp: 069 757 0760</a>
        <a className="hover:text-white" href="tel:07297934313">Call: 07297934313</a>
      </div>
    </div>
  </footer>
);

export default App;
