import { Navigate } from 'react-router-dom';
import { useAuth } from './AuthContext.jsx';
import { HOME_PATH } from '../utils/constants.js';
import FullPageSpinner from '../components/FullPageSpinner.jsx';

/**
 * Guard tampilan: halaman hanya dirender untuk role yang sesuai.
 * Ini hanya untuk UX; pembatasan sebenarnya ada di backend (setiap endpoint dicek role-nya).
 */
export default function RequireRole({ role, children }) {
  const { user, initializing } = useAuth();

  if (initializing) return <FullPageSpinner />;
  if (!user) return <Navigate to="/login" replace />;
  if (user.role !== role) return <Navigate to={HOME_PATH[user.role] || '/login'} replace />;
  return children;
}
