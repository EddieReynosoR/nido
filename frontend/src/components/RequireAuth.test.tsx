import { act, render, screen } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import GuestOnly from '@/components/GuestOnly';
import RequireAuth from '@/components/RequireAuth';
import { AuthProvider } from '@/context/auth/AuthContext';
import QueryProviderContext from '@/context/QueryProviderContext';
import { ApiError } from '@/lib/http';

const refreshTokenAsync = vi.fn();

vi.mock('@/api/auth', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/api/auth')>()),
  refresh: (...args: unknown[]) => refreshTokenAsync(...args),
}));

function renderApp(path: string) {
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
                  { path: '/', element: <p>App</p> },
                  { path: '/notes/:noteId', element: <p>Note</p> },
                ],
              },
              {
                Component: GuestOnly,
                children: [
                  { path: '/home', element: <p>Landing screen</p> },
                  { path: '/login', element: <p>Login screen</p> },
                ],
              },
            ],
          },
        ],
      },
    ],
    { initialEntries: [path] }
  );
  render(<RouterProvider router={router} />);
  return router;
}

describe('RequireAuth without a session', () => {
  beforeEach(() => {
    localStorage.clear();
    document.cookie = 'XSRF-TOKEN=csrf';
  });

  it('shows the landing page at the root', async () => {
    const router = renderApp('/');

    expect(await screen.findByText('Landing screen')).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/home');
  });

  it('shows login on a protected route and remembers where to return', async () => {
    const router = renderApp('/notes/1');

    expect(await screen.findByText('Login screen')).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
    expect(router.state.location.state.from.pathname).toBe('/notes/1');
  });
});

describe('RequireAuth when a session ends', () => {
  beforeEach(() => {
    refreshTokenAsync.mockReset();
    localStorage.clear();
    localStorage.setItem('isAuthenticated', 'true');
    document.cookie = 'XSRF-TOKEN=csrf';
  });

  it('shows login at the root when the session has expired', async () => {
    refreshTokenAsync.mockRejectedValue(
      new ApiError({ status: 401, code: 'refresh_token_expired' })
    );

    const router = renderApp('/');

    expect(await screen.findByText('Login screen')).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
  });

  it('shows login at the root when another tab logs out', async () => {
    refreshTokenAsync.mockResolvedValue({ accessToken: 'access-token' });

    const router = renderApp('/');
    expect(await screen.findByText('App')).toBeInTheDocument();

    act(() => {
      localStorage.removeItem('isAuthenticated');
      window.dispatchEvent(
        new StorageEvent('storage', { key: 'isAuthenticated', newValue: null })
      );
    });

    expect(await screen.findByText('Login screen')).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
  });
});
