import { BrowserRouter as Router, Routes, Route, Navigate, Link } from 'react-router-dom';
import { lazy, Suspense } from 'react';
import Navbar from './components/Navbar';
import CookieConsent from './components/CookieConsent';
import { hasValidSession } from './utils/auth';
import { openCookiePreferences } from './utils/cookieConsent';
const MarketingHome = lazy(() => import('./pages/MarketingHome'));
const Login = lazy(() => import('./pages/Login'));
const PasswordReset = lazy(() => import('./pages/PasswordReset'));
const VerifyEmail = lazy(() => import('./pages/VerifyEmail'));
const StudentDashboard = lazy(() => import('./pages/StudentDashboard'));
const InstitutionsDirectory = lazy(() => import('./pages/InstitutionsDirectory'));
const AdminInstitutions = lazy(() => import('./pages/AdminInstitutions'));
const AdminDashboard = lazy(() => import('./pages/AdminDashboard'));
const PrivacyPolicy = lazy(() => import('./pages/PrivacyPolicy'));
const CookiePolicy = lazy(() => import('./pages/CookiePolicy'));
const NotFound = lazy(() => import('./pages/NotFound'));

function PageFallback() {
  return (
    <div role="status" className="flex min-h-screen items-center justify-center text-gray-400">
      Loading…
    </div>
  );
}

function RoleRoute({ role, children }) {
  if (!hasValidSession(role)) {
    return <Navigate to="/login" replace />;
  }
  return children;
}

function App() {
  return (
    <Router>
      <div className="min-h-screen bg-dark-bg">
        <a
          href="#main-content"
          className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-[80] focus:rounded-lg focus:bg-primary-blue focus:px-4 focus:py-2 focus:text-sm focus:font-semibold focus:text-white"
        >
          Skip to main content
        </a>
        <Suspense fallback={<PageFallback />}>
          <Routes>
            <Route path="/" element={<><Navbar /><MarketingHome /><Footer /></>} />
            <Route path="/login" element={<Login />} />
            <Route path="/register" element={<Login />} />
            <Route path="/forgot-password" element={<PasswordReset />} />
            <Route path="/reset-password" element={<PasswordReset />} />
            <Route path="/verify-email" element={<VerifyEmail />} />
            <Route path="/privacy" element={<><Navbar /><PrivacyPolicy /><Footer /></>} />
            <Route path="/cookies" element={<><Navbar /><CookiePolicy /><Footer /></>} />
            {/* eslint-disable-next-line jsx-a11y/aria-role */}
            <Route path="/student/dashboard" element={<RoleRoute role="STUDENT"><StudentDashboard /></RoleRoute>} />
            {/* eslint-disable-next-line jsx-a11y/aria-role */}
            <Route path="/student/institutions" element={<RoleRoute role="STUDENT"><InstitutionsDirectory /></RoleRoute>} />
            {/* eslint-disable-next-line jsx-a11y/aria-role */}
            <Route path="/admin/dashboard" element={<RoleRoute role="ADMIN"><AdminDashboard /></RoleRoute>} />
            {/* eslint-disable-next-line jsx-a11y/aria-role */}
            <Route path="/admin/institutions" element={<RoleRoute role="ADMIN"><AdminInstitutions /></RoleRoute>} />
            <Route path="*" element={<><Navbar /><NotFound /><Footer /></>} />
          </Routes>
        </Suspense>
        <CookieConsent />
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
      <div className="flex flex-col gap-3 sm:items-end">
        <div className="flex flex-wrap gap-x-5 gap-y-2">
          <Link className="hover:text-white" to="/privacy">Privacy Policy</Link>
          <Link className="hover:text-white" to="/cookies">Cookie Policy</Link>
          <button type="button" onClick={openCookiePreferences} className="hover:text-white">
            Cookie settings
          </button>
        </div>
        <div className="flex flex-wrap gap-x-5 gap-y-2">
          <a className="hover:text-white" href="https://wa.me/27697570760">WhatsApp: 069 757 0760</a>
          <a className="hover:text-white" href="tel:07297934313">Call: 072 979 3431</a>
        </div>
      </div>
    </div>
  </footer>
);

export default App;
