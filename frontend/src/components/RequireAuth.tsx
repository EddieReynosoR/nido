import { useState } from 'react';
import Loader from '@/components/Loader';
import { useAuth } from '@/context/auth/AuthContext';
import { isAuthenticated } from '@/lib/auth';
import { Navigate, Outlet, useLocation } from 'react-router';

export default function RequireAuth() {
  const { status } = useAuth();
  const location = useLocation();
  const [hadSession] = useState(isAuthenticated);

  if (status === 'loading') return <Loader />;

  if (status === 'guest') {
    if (location.pathname === '/' && !hadSession)
      return <Navigate to="/home" replace />;

    return <Navigate to="/login" replace state={{ from: location }} />;
  }

  return <Outlet />;
}
