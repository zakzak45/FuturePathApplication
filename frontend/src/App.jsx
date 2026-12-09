import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router-dom';
import Navbar from './components/Navbar';
import MarketingHome from './pages/MarketingHome';
import Login from './pages/Login';
import StudentDashboard from './pages/StudentDashboard';
import AdminDashboard from './pages/AdminDashboard';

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
        <Routes>
          <Route path="/" element={<><Navbar /><MarketingHome /><Footer /></>} />
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Login />} />
          <Route path="/student/dashboard" element={<RoleRoute role="STUDENT"><StudentDashboard /></RoleRoute>} />
          <Route path="/admin/dashboard" element={<RoleRoute role="ADMIN"><AdminDashboard /></RoleRoute>} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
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
        <a className="hover:text-white" href="tel:0768156984">Call: 076 815 6984</a>
      </div>
    </div>
  </footer>
);

export default App;
