import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useQueryClient, type QueryClient } from '@tanstack/react-query';
import { useEffect } from 'react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import GuestOnly from '@/components/GuestOnly';
import RequireAuth from '@/components/RequireAuth';
import { AuthProvider } from '@/context/auth/AuthContext';
import QueryProviderContext from '@/context/QueryProviderContext';
import { ACTIVE_SPACE_KEY } from '@/lib/space';
import LandingPage from '@/pages/LandingPage';

const PREVIOUS_CONTENT_KEY = ['content', 'previous-account-space'];

const fetchMock = vi.fn(async (url: string) => {
  if (url.endsWith('/auth/demo')) {
    return new Response(JSON.stringify({ accessToken: 'demo-access-token' }));
  }
  throw new TypeError(`Unexpected request: ${url}`);
});

let queryClient: QueryClient | undefined;

function CaptureQueryClient() {
  const client = useQueryClient();
  useEffect(() => {
    queryClient = client;
  }, [client]);
  return null;
}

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
                children: [
                  {
                    path: '/home',
                    element: (
                      <>
                        <CaptureQueryClient />
                        <LandingPage />
                      </>
                    ),
                  },
                ],
              },
            ],
          },
        ],
      },
    ],
    { initialEntries: ['/home'] }
  );
  render(<RouterProvider router={router} />);
}

describe('AuthProvider demo', () => {
  beforeEach(() => {
    document.cookie = 'XSRF-TOKEN=csrf';
    localStorage.setItem(ACTIVE_SPACE_KEY, 'previous-account-space');
    vi.stubEnv('VITE_DEMO_MODE', 'true');
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
    fetchMock.mockClear();
    queryClient = undefined;
  });

  it("starting a demo discards the previous account's cached data and active space", async () => {
    const user = userEvent.setup();
    renderLandingPage();
    act(() => {
      queryClient!.setQueryData(PREVIOUS_CONTENT_KEY, {
        topics: [],
        notes: [],
      });
    });

    await user.click(
      screen.getAllByRole('button', { name: 'Try the demo' })[0]
    );

    expect(await screen.findByText('Inside the app')).toBeInTheDocument();
    expect(queryClient!.getQueryData(PREVIOUS_CONTENT_KEY)).toBeUndefined();
    expect(localStorage.getItem(ACTIVE_SPACE_KEY)).toBeNull();
  });
});
