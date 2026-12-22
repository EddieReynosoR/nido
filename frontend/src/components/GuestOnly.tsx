import Loader from '@/components/Loader';
import { useAuth } from '@/context/auth/AuthContext';
import { Navigate, Outlet } from 'react-router';

export default function GuestOnly() {
  const { status } = useAuth();

  if (status === 'loading') return <Loader />;

  if (status === 'authed') return <Navigate to="/" replace />;

  return <Outlet />;
}
