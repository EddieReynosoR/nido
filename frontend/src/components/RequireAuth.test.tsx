import { render, screen } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { beforeEach, describe, expect, it } from 'vitest';
import GuestOnly from '@/components/GuestOnly';
import RequireAuth from '@/components/RequireAuth';
import { AuthProvider } from '@/context/auth/AuthContext';
import QueryProviderContext from '@/context/QueryProviderContext';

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
