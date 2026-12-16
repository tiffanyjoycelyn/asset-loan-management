import { Navigate, Route, Routes } from 'react-router-dom';
import { useAuth } from './auth/AuthContext.jsx';
import RequireRole from './auth/RequireRole.jsx';
import FullPageSpinner from './components/FullPageSpinner.jsx';
import LoginPage from './pages/LoginPage.jsx';
import AdminPage from './pages/AdminPage.jsx';
import UserPage from './pages/UserPage.jsx';
import { HOME_PATH, ROLES } from './utils/constants.js';

function HomeRedirect() {
  const { user, initializing } = useAuth();
  if (initializing) return <FullPageSpinner />;
  return <Navigate to={user ? HOME_PATH[user.role] : '/login'} replace />;
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route
        path="/admin"
        element={
          <RequireRole role={ROLES.ADMIN}>
            <AdminPage />
          </RequireRole>
        }
      />
      <Route
        path="/user"
        element={
          <RequireRole role={ROLES.USER}>
            <UserPage />
          </RequireRole>
        }
      />
      <Route path="*" element={<HomeRedirect />} />
    </Routes>
  );
}
