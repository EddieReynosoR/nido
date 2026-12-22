import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { toast } from 'sonner';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import App from '@/App';
import GuestOnly from '@/components/GuestOnly';
import RequireAuth from '@/components/RequireAuth';
import { AuthProvider, useAuth } from '@/context/auth/AuthContext';
import QueryProviderContext from '@/context/QueryProviderContext';
import { SpaceProvider } from '@/context/SpaceContext';
import { useSpaceContent } from '@/hooks/spaces/use-space-content';
import HomePage from '@/pages/HomePage';
import LoginPage from '@/pages/LoginPage';

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status });
}

function SpaceContent() {
  const { accessToken } = useAuth();
  useSpaceContent('space-1', accessToken);
  return <p>Inside the app</p>;
}

function renderApp(initialPath: string) {
  const router = createMemoryRouter(
    [
      {
        Component: QueryProviderContext,
        children: [
          {
            Component: AuthProvider,
            children: [
              {
                Component: RequireAuth,
                children: [{ path: '/', element: <SpaceContent /> }],
              },
              {
                Component: GuestOnly,
                children: [{ path: '/login', Component: LoginPage }],
              },
            ],
          },
        ],
      },
    ],
    { initialEntries: [initialPath] }
  );
  render(<RouterProvider router={router} />);
  return router;
}

function renderHome() {
  const router = createMemoryRouter(
    [
      {
        Component: QueryProviderContext,
        children: [
          {
            Component: AuthProvider,
            children: [
              {
                Component: RequireAuth,
                children: [
                  {
                    Component: SpaceProvider,
                    children: [
                      {
                        Component: App,
                        path: '/',
                        children: [{ Component: HomePage, index: true }],
                      },
                    ],
                  },
                ],
              },
              {
                Component: GuestOnly,
                children: [{ path: '/login', Component: LoginPage }],
              },
            ],
          },
        ],
      },
    ],
    { initialEntries: ['/login'] }
  );
  render(<RouterProvider router={router} />);
  return router;
}

describe('AuthProvider demo ended', () => {
  beforeEach(() => {
    document.cookie = 'XSRF-TOKEN=csrf';
    vi.stubEnv('VITE_DEMO_MODE', 'true');
  });

  afterEach(() => {
    toast.dismiss();
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
  });

  it('a demo whose hour passes while the app is in use goes to login with the demo ended message', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string) => {
        if (url.endsWith('/auth/demo')) {
          return json({ accessToken: 'demo-access-token' });
        }
        if (url.endsWith('/auth/refresh')) {
          return json({ error: 'refresh_token_expired' }, 401);
        }
        return json({ error: 'expired_token' }, 401);
      })
    );
    const user = userEvent.setup();
    const router = renderApp('/login');

    await user.click(
      await screen.findByRole('button', { name: 'Try the demo' })
    );

    expect(await screen.findByText('Your demo has ended')).toBeInTheDocument();
    expect(
      screen.getByText('Start a new demo or sign in to continue.')
    ).toBeInTheDocument();
    expect(screen.queryByText('Session expired')).not.toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
  });

  it('opening Nido after the demo expired shows the demo ended message', async () => {
    let expired = false;
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string) => {
        if (url.endsWith('/auth/demo')) {
          return json({ accessToken: 'demo-access-token' });
        }
        if (url.endsWith('/auth/refresh')) {
          return json({ error: 'refresh_token_expired' }, 401);
        }
        if (expired) {
          return json({ error: 'expired_token' }, 401);
        }
        return json({ topics: [], notes: [] });
      })
    );
    const user = userEvent.setup();
    renderApp('/login');
    await user.click(
      await screen.findByRole('button', { name: 'Try the demo' })
    );
    await screen.findByText('Inside the app');
    cleanup();
    expired = true;

    const router = renderApp('/');

    expect(await screen.findByText('Your demo has ended')).toBeInTheDocument();
    expect(
      screen.getByText('Start a new demo or sign in to continue.')
    ).toBeInTheDocument();
    expect(screen.queryByText('Session expired')).not.toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
  });

  it('opening Nido after the demo was erased shows the demo ended message', async () => {
    let erased = false;
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string) => {
        if (url.endsWith('/auth/demo')) {
          return json({ accessToken: 'demo-access-token' });
        }
        if (url.endsWith('/auth/refresh')) {
          return json({ error: 'refresh_token_invalid' }, 401);
        }
        if (erased) {
          return json({ error: 'expired_token' }, 401);
        }
        return json({ topics: [], notes: [] });
      })
    );
    const user = userEvent.setup();
    renderApp('/login');
    await user.click(
      await screen.findByRole('button', { name: 'Try the demo' })
    );
    await screen.findByText('Inside the app');
    cleanup();
    erased = true;

    const router = renderApp('/');

    expect(await screen.findByText('Your demo has ended')).toBeInTheDocument();
    expect(
      screen.getByText('Start a new demo or sign in to continue.')
    ).toBeInTheDocument();
    expect(screen.queryByText('Session expired')).not.toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
  });

  it('a demo erased while the app is in use shows the demo ended message instead of account unavailable', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string) => {
        if (url.endsWith('/auth/demo')) {
          return json({ accessToken: 'demo-access-token' });
        }
        return json({ error: 'account_unavailable' }, 401);
      })
    );
    const user = userEvent.setup();
    const router = renderApp('/login');

    await user.click(
      await screen.findByRole('button', { name: 'Try the demo' })
    );

    expect(await screen.findByText('Your demo has ended')).toBeInTheDocument();
    expect(
      screen.getByText('Start a new demo or sign in to continue.')
    ).toBeInTheDocument();
    expect(
      screen.queryByText('Your account is no longer available')
    ).not.toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
  });

  it('a demo that cannot reach the server does not show the demo ended message', async () => {
    let offline = false;
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string) => {
        if (offline) {
          throw new TypeError('Failed to fetch');
        }
        if (url.endsWith('/auth/demo')) {
          return json({ accessToken: 'demo-access-token' });
        }
        return json({ topics: [], notes: [] });
      })
    );
    const user = userEvent.setup();
    renderApp('/login');
    await user.click(
      await screen.findByRole('button', { name: 'Try the demo' })
    );
    await screen.findByText('Inside the app');
    cleanup();
    offline = true;

    renderApp('/');

    expect(
      await screen.findByText('Unable to reach the server')
    ).toBeInTheDocument();
    expect(screen.queryByText('Your demo has ended')).not.toBeInTheDocument();
  });

  it('a demo whose renewal fails with a server error does not show the demo ended message', async () => {
    let failing = false;
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string) => {
        if (url.endsWith('/auth/demo')) {
          return json({ accessToken: 'demo-access-token' });
        }
        if (failing && url.endsWith('/auth/refresh')) {
          return json({ error: 'internal_error' }, 500);
        }
        return json({ topics: [], notes: [] });
      })
    );
    const user = userEvent.setup();
    renderApp('/login');
    await user.click(
      await screen.findByRole('button', { name: 'Try the demo' })
    );
    await screen.findByText('Inside the app');
    cleanup();
    failing = true;

    renderApp('/');

    expect(await screen.findByText('Server error')).toBeInTheDocument();
    expect(screen.queryByText('Your demo has ended')).not.toBeInTheDocument();
  });

  it('a regular session that cannot be renewed does not show the demo ended message', async () => {
    localStorage.setItem('isAuthenticated', 'true');
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => json({ error: 'refresh_token_expired' }, 401))
    );

    const router = renderApp('/');

    expect(await screen.findByText('Session expired')).toBeInTheDocument();
    expect(screen.queryByText('Your demo has ended')).not.toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
  });

  it('signing in with a regular account after a demo does not show the demo ended message when that session expires', async () => {
    localStorage.setItem('isDemoSession', 'true');
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string) => {
        if (url.endsWith('/auth/login')) {
          return json({ accessToken: 'regular-access-token' });
        }
        if (url.endsWith('/auth/refresh')) {
          return json({ error: 'refresh_token_expired' }, 401);
        }
        return json({ error: 'expired_token' }, 401);
      })
    );
    const user = userEvent.setup();
    const router = renderApp('/login');

    await user.type(await screen.findByLabelText('Email'), 'ana@example.com');
    await user.type(screen.getByLabelText('Password'), 'password123');
    await user.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByText('Session expired')).toBeInTheDocument();
    expect(screen.queryByText('Your demo has ended')).not.toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
  });

  it('logging out of a demo lands on login with the demo ended message', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string) => {
        if (url.endsWith('/auth/demo')) {
          return json({ accessToken: 'demo-access-token' });
        }
        if (url.endsWith('/auth/logout')) {
          return new Response(null, { status: 204 });
        }
        return json({ content: [] });
      })
    );
    const user = userEvent.setup();
    const router = renderHome();
    await user.click(
      await screen.findByRole('button', { name: 'Try the demo' })
    );

    await user.click(await screen.findByRole('button', { name: 'Account' }));
    await user.click(await screen.findByRole('menuitem', { name: 'Log out' }));

    expect(await screen.findByText('Your demo has ended')).toBeInTheDocument();
    await new Promise((resolve) => setTimeout(resolve, 500));
    expect(screen.getByText('Your demo has ended')).toBeInTheDocument();
    expect(
      screen.getByText('Start a new demo or sign in to continue.')
    ).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
  });

  it('a demo logout that fails does not show the demo ended message', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string) => {
        if (url.endsWith('/auth/demo')) {
          return json({ accessToken: 'demo-access-token' });
        }
        if (url.endsWith('/auth/logout')) {
          return json({ error: 'internal_error' }, 500);
        }
        return json({ content: [] });
      })
    );
    const user = userEvent.setup();
    renderHome();
    await user.click(
      await screen.findByRole('button', { name: 'Try the demo' })
    );

    await user.click(await screen.findByRole('button', { name: 'Account' }));
    await user.click(await screen.findByRole('menuitem', { name: 'Log out' }));

    expect(await screen.findByText('Could not log out')).toBeInTheDocument();
    expect(screen.queryByText('Your demo has ended')).not.toBeInTheDocument();
  });

  it('logging out of a regular account does not show the demo ended message', async () => {
    localStorage.setItem('isDemoSession', 'true');
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string) => {
        if (url.endsWith('/auth/login')) {
          return json({ accessToken: 'regular-access-token' });
        }
        if (url.endsWith('/auth/logout')) {
          return new Response(null, { status: 204 });
        }
        return json({ content: [] });
      })
    );
    const user = userEvent.setup();
    const router = renderHome();
    await user.type(await screen.findByLabelText('Email'), 'ana@example.com');
    await user.type(screen.getByLabelText('Password'), 'password123');
    await user.click(screen.getByRole('button', { name: 'Sign in' }));

    await user.click(await screen.findByRole('button', { name: 'Account' }));
    await user.click(await screen.findByRole('menuitem', { name: 'Log out' }));

    await waitFor(() => expect(router.state.location.pathname).toBe('/login'));
    expect(screen.queryByText('Your demo has ended')).not.toBeInTheDocument();
  });
});
