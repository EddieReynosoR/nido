import { BookText, Loader2 } from 'lucide-react';
import { Button } from './ui/button';
import { Link } from 'react-router';
import ThemeToogle from './ThemeToogle';
import { useAuth } from '@/context/auth/AuthContext';
import { isDemoMode } from '@/lib/auth';

export default function LandingNavbar() {
  const { startDemo, canStartDemo, isStartingDemo } = useAuth();

  return (
    <header className="w-full">
      <nav className="mx-auto flex max-w-6xl items-center justify-between px-6 py-5">
        <div className="flex items-center gap-2">
          <BookText className="h-6 w-6 text-foreground" aria-hidden="true" />
          <span className="text-lg font-semibold tracking-tight">Nido</span>
        </div>

        <div className="flex items-center gap-4">
          <Link to="/login">Login</Link>
          {isDemoMode() ? (
            <Button
              className="cursor-pointer rounded-full px-5 font-medium"
              onClick={startDemo}
              disabled={!canStartDemo || isStartingDemo}
            >
              {isStartingDemo && <Loader2 className="size-4 animate-spin" />}
              {isStartingDemo ? 'Preparing your demo...' : 'Try the demo'}
            </Button>
          ) : (
            <Button className="rounded-full px-5 font-medium" asChild>
              <Link to="/signup">Sign up</Link>
            </Button>
          )}
          <ThemeToogle />
        </div>
      </nav>
    </header>
  );
}
