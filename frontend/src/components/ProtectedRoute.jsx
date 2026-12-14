import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';

export default function ProtectedRoute({ children, role }) {
  const { user, loading, hasRole } = useAuth();
  const location = useLocation();
  if (loading) return <div className="page-loader"><span className="spinner-border text-success" /></div>;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname+location.search+location.hash, returnState:location.state }} />;
  if (role && !hasRole(role)) return <Navigate to="/" replace />;
  return children;
}
