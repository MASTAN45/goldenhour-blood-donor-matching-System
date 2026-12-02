import { Navigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export const ProtectedRoute = ({ children, role }) => {
  const { user, loading } = useAuth();

  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-midnight">
        <div className="animate-spin w-16 h-16 border-4 border-gold border-t-transparent rounded-full"></div>
      </div>
    );
  }

  if (!user) {
    return <Navigate to="/login" replace />;
  }

  if (role && user.role !== role) {
    const homeRoutes = {
      DONOR: '/donor',
      REQUESTER: '/hospital',
      ADMIN: '/admin'
    };
    return <Navigate to={homeRoutes[user.role] || '/login'} replace />;
  }

  return children;
};