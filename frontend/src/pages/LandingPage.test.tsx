import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import GuestOnly from '@/components/GuestOnly';
import RequireAuth from '@/components/RequireAuth';
import { AuthProvider } from '@/context/auth/AuthContext';
import QueryProviderContext from '@/context/QueryProviderContext';
import LandingPage from '@/pages/LandingPage';

const fetchMock = vi.fn(async (url: string) => {
  if (url.endsWith('/auth/refresh')) {
    return new Response(
      JSON.stringify({ accessToken: 'refreshed-access-token' })
    );
  }
  if (url.endsWith('/auth/demo')) {
    return new Response(JSON.stringify({ accessToken: 'demo-access-token' }));
  }
  throw new TypeError(`Unexpected request: ${url}`);
});

function renderLandingPage() {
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
                children: [{ path: '/home', Component: LandingPage }],
              },
              { path: '/login', element: <p>Login screen</p> },
            ],
          },
        ],
      },
    ],
    { initialEntries: ['/home'] }
  );
  render(<RouterProvider router={router} />);
  return router;
}

describe('LandingPage demo', () => {
  beforeEach(() => {
    document.cookie = 'XSRF-TOKEN=csrf';
    vi.stubEnv('VITE_DEMO_MODE', 'true');
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
    fetchMock.mockClear();
    localStorage.clear();
  });

  it('clicking the demo button on the landing page enters the app signed in', async () => {
    const user = userEvent.setup();
    const router = renderLandingPage();

    await user.click(
      screen.getAllByRole('button', { name: 'Try the demo' })[0]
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

  it('a demo user opening the landing page is taken to the app', async () => {
    localStorage.setItem('isAuthenticated', 'true');
    localStorage.setItem('isDemoSession', 'true');
    const router = renderLandingPage();

    expect(await screen.findByText('Inside the app')).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/');
    expect(localStorage.getItem('isDemoSession')).toBe('true');
    expect(fetchMock).toHaveBeenCalledExactlyOnceWith(
      expect.stringMatching(/\/auth\/refresh$/),
      expect.anything()
    );
  });

  it('a regular user opening the landing page is taken to the app', async () => {
    localStorage.setItem('isAuthenticated', 'true');
    const router = renderLandingPage();

    expect(await screen.findByText('Inside the app')).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/');
    expect(localStorage.getItem('isDemoSession')).toBeNull();
    expect(fetchMock).toHaveBeenCalledExactlyOnceWith(
      expect.stringMatching(/\/auth\/refresh$/),
      expect.anything()
    );
  });

  it('a visitor without a session sees the landing page and its demo button', async () => {
    const router = renderLandingPage();

    const buttons = await screen.findAllByRole('button', {
      name: 'Try the demo',
    });
    for (const button of buttons) {
      expect(button).toBeEnabled();
    }
    expect(router.state.location.pathname).toBe('/home');
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('shows no demo button while the session is loading', async () => {
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT';
    fetchMock.mockImplementationOnce(() => new Promise<Response>(() => {}));
    renderLandingPage();

    expect(
      screen.queryByRole('button', { name: 'Try the demo' })
    ).not.toBeInTheDocument();
    await vi.waitFor(() =>
      expect(fetchMock).toHaveBeenCalledExactlyOnceWith(
        expect.stringMatching(/\/auth\/csrf$/),
        expect.anything()
      )
    );
  });

  it('keeps the demo buttons disabled when the CSRF token cannot be fetched', async () => {
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT';
    fetchMock.mockImplementationOnce(async () => {
      throw new TypeError('Failed to fetch');
    });
    renderLandingPage();

    const buttons = await screen.findAllByRole('button', {
      name: 'Try the demo',
    });
    for (const button of buttons) {
      expect(button).toBeDisabled();
    }
    expect(fetchMock).toHaveBeenCalledExactlyOnceWith(
      expect.stringMatching(/\/auth\/csrf$/),
      expect.anything()
    );
  });
});

describe('LandingPage without demo mode', () => {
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

  it('a visitor sees no sign up option on the landing page when demo mode is off', async () => {
    renderLandingPage();

    expect(
      await screen.findByRole('link', { name: 'Login' })
    ).toBeInTheDocument();
    expect(screen.queryAllByText(/sign up/i)).toHaveLength(0);
  });
});
