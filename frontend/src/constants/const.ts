export const AUTO_EXPAND_DELAY_MS = 600;

export const rotateChevronWhenOpen =
  '[&[data-state=open]>svg:last-child]:rotate-90';

export const grabCursor = 'cursor-grab active:cursor-grabbing';

export const revealOnHover =
  'md:opacity-0 group-hover/menu-item:opacity-100 group-has-[:focus-visible]/menu-item:opacity-100 aria-expanded:opacity-100';

export const revealOnHoverSub =
  'top-1 md:opacity-0 group-hover/menu-sub-item:opacity-100 group-has-[:focus-visible]/menu-sub-item:opacity-100 aria-expanded:opacity-100';

export const LOGIN_MUTATION_KEY = ['login'] as const;
export const DEMO_SESSION_KEY = 'isDemoSession';
export const DEMO_ENDED_TOAST_ID = 'demo-ended';
export const AUTHENTICATED_KEY = 'isAuthenticated';
