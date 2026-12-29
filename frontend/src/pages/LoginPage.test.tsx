import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import GuestOnly from '@/components/GuestOnly';
import RequireAuth from '@/components/RequireAuth';
import { AuthProvider } from '@/context/auth/AuthContext';
import QueryProviderContext from '@/context/QueryProviderContext';
import LoginPage from '@/pages/LoginPage';

const fetchMock = vi.fn(async (url: string) => {
  if (url.endsWith('/auth/demo')) {
    return new Response(JSON.stringify({ accessToken: 'demo-access-token' }));
  }
  throw new TypeError(`Unexpected request: ${url}`);
});

function renderLoginPage() {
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
                children: [{ path: '/', element: <p>Inside the app</p> }],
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

describe('LoginPage demo', () => {
  beforeEach(() => {
    document.cookie = 'XSRF-TOKEN=csrf';
    vi.stubEnv('VITE_DEMO_MODE', 'true');
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
    fetchMock.mockClear();
  });

  it('clicking the demo button on the login page enters the app signed in', async () => {
    const user = userEvent.setup();
    const router = renderLoginPage();

    await user.click(
      await screen.findByRole('button', { name: 'Try the demo' })
    );

    expect(await screen.findByText('Inside the app')).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/');
    expect(fetchMock).toHaveBeenCalledExactlyOnceWith(
      expect.stringMatching(/\/auth\/demo$/),
      expect.objectContaining({
        method: 'POST',
        credentials: 'include',
        headers: expect.objectContaining({ 'X-XSRF-TOKEN': 'csrf' }),
      })
    );
  });
});

describe('LoginPage without demo mode', () => {
  beforeEach(() => {
    document.cookie = 'XSRF-TOKEN=csrf';
    vi.stubEnv('VITE_DEMO_MODE', 'false');
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
    fetchMock.mockClear();
  });

  it('a visitor sees no sign up option on the login page when demo mode is off', async () => {
    renderLoginPage();

    expect(
      await screen.findByRole('button', { name: 'Sign in' })
    ).toBeInTheDocument();
    expect(screen.queryByText(/sign up/i)).not.toBeInTheDocument();
    expect(
      screen.queryByText(/don't have an account/i)
    ).not.toBeInTheDocument();
  });
});
