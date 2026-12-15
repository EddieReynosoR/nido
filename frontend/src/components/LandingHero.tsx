import { Link } from 'react-router';
import { Button } from './ui/button';
import { Loader2 } from 'lucide-react';
import { useAuth } from '@/context/auth/AuthContext';
import { isDemoMode } from '@/lib/auth';

export default function LandingHero() {
  const { startDemo, canStartDemo, isStartingDemo } = useAuth();

  return (
    <section className="mx-auto flex max-w-6xl flex-1 flex-col items-center justify-center px-6 pb-18 text-center">
      <h1 className="mx-auto max-w-3xl text-balance text-5xl font-bold leading-[1.05] tracking-tight sm:text-6xl md:text-7xl">
        All Your Learning.{' '}
        <span className="text-muted-foreground dark:text-muted-foreground/60">
          One Single Place.
        </span>
      </h1>

      <p className="mx-auto mt-6 max-w-md text-pretty text-base leading-relaxed text-muted-foreground">
        Keep every note, resource, and study session organized in one place — so
        you can focus on learning, not searching.
      </p>

      <div className="mt-8">
        {isDemoMode() ? (
          <Button
            size="lg"
            className="cursor-pointer rounded-full px-7 text-base font-medium"
            onClick={startDemo}
            disabled={!canStartDemo || isStartingDemo}
          >
            {isStartingDemo && <Loader2 className="size-4 animate-spin" />}
            {isStartingDemo ? 'Preparing your demo...' : 'Try the demo'}
          </Button>
        ) : (
          <Button
            size="lg"
            className="rounded-full px-7 text-base font-medium"
            asChild
          >
            <Link to="/signup">Sign up</Link>
          </Button>
        )}
      </div>
    </section>
  );
}
