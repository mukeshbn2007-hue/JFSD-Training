import { Navigate, Route, Routes } from 'react-router-dom';
import { useAuth } from './auth.jsx';
import Navbar from './components/Navbar.jsx';
import Login from './pages/Login.jsx';
import Register from './pages/Register.jsx';
import ContributorDashboard from './pages/ContributorDashboard.jsx';
import ReviewerDashboard from './pages/ReviewerDashboard.jsx';

const home = (user) => (user ? (user.role === 'REVIEWER' ? '/reviewer' : '/contributor') : '/login');

/** Redirects to login if signed out, and to the user's own dashboard if the role does not match. */
function Protected({ role, children }) {
  const { user } = useAuth();
  if (!user) return <Navigate to="/login" replace />;
  if (user.role !== role) return <Navigate to={home(user)} replace />;
  return children;
}

function Guest({ children }) {
  const { user } = useAuth();
  return user ? <Navigate to={home(user)} replace /> : children;
}

export default function App() {
  const { user } = useAuth();
  return (
    <>
      <Navbar />
      <main className="container">
        <Routes>
          <Route path="/login" element={<Guest><Login /></Guest>} />
          <Route path="/register" element={<Guest><Register /></Guest>} />
          <Route path="/contributor" element={<Protected role="CONTRIBUTOR"><ContributorDashboard /></Protected>} />
          <Route path="/reviewer" element={<Protected role="REVIEWER"><ReviewerDashboard /></Protected>} />
          <Route path="*" element={<Navigate to={home(user)} replace />} />
        </Routes>
      </main>
    </>
  );
}
