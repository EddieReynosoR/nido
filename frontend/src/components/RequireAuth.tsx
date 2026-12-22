import Loader from '@/components/Loader';
import { useAuth } from '@/context/auth/AuthContext';
import { Navigate, Outlet, useLocation } from 'react-router';

export default function RequireAuth() {
  const { status } = useAuth();
  const location = useLocation();

  if (status === 'loading') return <Loader />;

  if (status === 'guest')
    return <Navigate to="/login" replace state={{ from: location }} />;

  return <Outlet />;
}
