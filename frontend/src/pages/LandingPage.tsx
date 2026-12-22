import LandingHero from '@/components/LandingHero';
import LandingNavbar from '@/components/LandingNavbar';

export default function LandingPage() {
  return (
    <main className="flex min-h-screen flex-col bg-background text-foreground">
      <LandingNavbar />
      <LandingHero />
    </main>
  );
}
