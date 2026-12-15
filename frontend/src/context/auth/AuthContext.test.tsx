import { act, render, screen, waitFor } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { toast } from 'sonner';
import { AuthProvider, useAuth } from '@/context/auth/AuthContext';
import QueryProviderContext from '@/context/QueryProviderContext';
import { ApiError } from '@/lib/http';

const refreshTokenAsync = vi.fn();

vi.mock('sonner', () => ({
  toast: { error: vi.fn() },
  Toaster: () => null,
}));

vi.mock('@/api/auth', () => ({
  refresh: (...args: unknown[]) => refreshTokenAsync(...args),
  demo: vi.fn(),
}));

vi.mock('@/hooks/use-csrf', () => ({
  useCsrf: () => ({ mutate: vi.fn() }),
}));

vi.mock('@/hooks/use-login', () => ({
  useLogin: () => ({ mutate: vi.fn(), isPending: false }),
}));

vi.mock('@/hooks/use-logout', () => ({
  useLogout: () => ({ mutate: vi.fn() }),
}));

function Status() {
  const { status } = useAuth();
  return <p>{status}</p>;
}

function stubSharedLocks() {
  let queue: Promise<unknown> = Promise.resolve();
  Object.defineProperty(navigator, 'locks', {
    configurable: true,
    value: {
      request: (_name: string, callback: () => Promise<unknown>) => {
        const result = queue.then(callback);
        queue = result.catch(() => undefined);
        return result;
      },
    },
  });
}

function renderApp() {
  const router = createMemoryRouter(
    [
      {
        Component: QueryProviderContext,
        children: [
          {
            Component: AuthProvider,
            children: [
              { path: '/', element: <Status /> },
              { path: '/login', element: null },
            ],
          },
        ],
      },
    ],
    { initialEntries: ['/'] }
  );
  render(<RouterProvider router={router} />);
  return router;
}

describe('AuthProvider startup refresh', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
    localStorage.setItem('isAuthenticated', 'true');
    document.cookie = 'XSRF-TOKEN=csrf';
    stubSharedLocks();
  });

  afterEach(() => {
    Reflect.deleteProperty(navigator, 'locks');
  });

  it('keeps two simultaneously loading tabs signed in', async () => {
    let active = 0;
    refreshTokenAsync.mockImplementation(async () => {
      active++;
      const overlapped = active > 1;
      await new Promise((resolve) => setTimeout(resolve, 20));
      active--;
      if (overlapped) {
        throw new ApiError({ status: 401, code: 'refresh_token_invalid' });
      }
      return { accessToken: 'access-token' };
    });

    const firstTab = renderApp();
    const secondTab = renderApp();

    await waitFor(() => expect(screen.getAllByText('authed')).toHaveLength(2));
    expect(firstTab.state.location.pathname).toBe('/');
    expect(secondTab.state.location.pathname).toBe('/');
    expect(toast.error).not.toHaveBeenCalled();
    expect(localStorage.getItem('isAuthenticated')).toBe('true');
  });

  it('shows the account unavailable message and goes to login when the refresh fails with account_unavailable', async () => {
    refreshTokenAsync.mockRejectedValue(
      new ApiError({ status: 401, code: 'account_unavailable' })
    );

    const router = renderApp();

    await waitFor(() => expect(router.state.location.pathname).toBe('/login'));
    expect(toast.error).toHaveBeenCalledTimes(1);
    expect(toast.error).toHaveBeenCalledWith(
      'Your account is no longer available',
      expect.any(Object)
    );
    expect(toast.error).not.toHaveBeenCalledWith(
      'Session expired',
      expect.anything()
    );
    expect(localStorage.getItem('isAuthenticated')).toBeNull();
  });

  it('goes to login with the session invalid message when the refresh fails with refresh_token_invalid', async () => {
    refreshTokenAsync.mockRejectedValue(
      new ApiError({ status: 401, code: 'refresh_token_invalid' })
    );

    const router = renderApp();

    await waitFor(() => expect(router.state.location.pathname).toBe('/login'));
    expect(toast.error).toHaveBeenCalledTimes(1);
    expect(toast.error).toHaveBeenCalledWith(
      'Session invalid',
      expect.any(Object)
    );
    expect(localStorage.getItem('isAuthenticated')).toBeNull();
  });

  it('goes to login with the session expired message when the refresh fails with refresh_token_expired', async () => {
    refreshTokenAsync.mockRejectedValue(
      new ApiError({ status: 401, code: 'refresh_token_expired' })
    );

    const router = renderApp();

    await waitFor(() => expect(router.state.location.pathname).toBe('/login'));
    expect(toast.error).toHaveBeenCalledTimes(1);
    expect(toast.error).toHaveBeenCalledWith(
      'Session expired',
      expect.any(Object)
    );
  });

  it('goes to login without an error when another tab logs out', async () => {
    refreshTokenAsync.mockResolvedValue({ accessToken: 'access-token' });

    const router = renderApp();
    await waitFor(() => expect(screen.getByText('authed')).toBeTruthy());

    act(() => {
      localStorage.removeItem('isAuthenticated');
      window.dispatchEvent(
        new StorageEvent('storage', {
          key: 'isAuthenticated',
          oldValue: 'true',
          newValue: null,
        })
      );
    });

    await waitFor(() => expect(router.state.location.pathname).toBe('/login'));
    expect(toast.error).not.toHaveBeenCalled();
  });

  it('signs in when another tab logs in', async () => {
    localStorage.removeItem('isAuthenticated');
    refreshTokenAsync.mockResolvedValue({ accessToken: 'access-token' });

    renderApp();
    await waitFor(() => expect(screen.getByText('guest')).toBeTruthy());

    act(() => {
      localStorage.setItem('isAuthenticated', 'true');
      window.dispatchEvent(
        new StorageEvent('storage', {
          key: 'isAuthenticated',
          oldValue: null,
          newValue: 'true',
        })
      );
    });

    await waitFor(() => expect(screen.getByText('authed')).toBeTruthy());
    expect(toast.error).not.toHaveBeenCalled();
  });
});
