import LandingHero from '@/components/LandingHero';
import LandingNavbar from '@/components/LandingNavbar';
import Loader from '@/components/Loader';
import { useAuth } from '@/context/auth/AuthContext';
import { Navigate } from 'react-router';

export default function LandingPage() {
  const { status } = useAuth();

  if (status === 'loading') return <Loader />;

  if (status === 'authed') return <Navigate to="/" replace />;

  return (
    <main className="flex min-h-screen flex-col bg-background text-foreground">
      <LandingNavbar />
      <LandingHero />
    </main>
  );
}
