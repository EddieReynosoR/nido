import { render, screen } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import RequireAuth from '@/components/RequireAuth';
import { AuthProvider, useAuth } from '@/context/AuthContext';
import QueryProviderContext from '@/context/QueryProviderContext';
import { useSpaceContent } from '@/hooks/spaces/use-space-content';

const issuedTokens: string[] = [];

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status });
}

const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
  if (url.endsWith('/auth/refresh')) {
    const accessToken = `access-token-${issuedTokens.length + 1}`;
    issuedTokens.push(accessToken);
    return json({ accessToken });
  }
  if (url.endsWith('/api/space/content?spaceId=space-1')) {
    const authorization = new Headers(init?.headers).get('Authorization');
    if (authorization !== 'Bearer access-token-2') {
      return json(
        {
          error: 'expired_token',
          error_description: 'The access token expired',
        },
        401
      );
    }
    return json({
      topics: [{ topicId: 'topic-1', name: 'Biology', topics: [], notes: [] }],
      notes: [],
    });
  }
  throw new TypeError(`Unexpected request: ${url}`);
});

function SpaceContent() {
  const { accessToken } = useAuth();
  const { data } = useSpaceContent('space-1', accessToken);
  return (
    <ul>
      {data?.topics.map((topic) => (
        <li key={topic.topicId}>{topic.name}</li>
      ))}
    </ul>
  );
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
              {
                Component: RequireAuth,
                children: [{ path: '/', element: <SpaceContent /> }],
              },
              { path: '/login', element: <p>Login screen</p> },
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

describe('AuthProvider expired access token', () => {
  beforeEach(() => {
    document.cookie = 'XSRF-TOKEN=csrf';
    localStorage.setItem('isAuthenticated', 'true');
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    fetchMock.mockClear();
    issuedTokens.length = 0;
  });

  it('a request rejected with expired_token renews the session and keeps the user signed in', async () => {
    const router = renderApp();

    expect(await screen.findByText('Biology')).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/');
    expect(issuedTokens).toHaveLength(2);
    expect(screen.queryByText('Session expired')).not.toBeInTheDocument();
  });

  it('a request rejected with expired_token goes to login when the session cannot be renewed', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url: string, init?: RequestInit) => {
        if (url.endsWith('/auth/refresh') && issuedTokens.length > 0) {
          return json(
            {
              error: 'refresh_token_expired',
              error_description:
                'The refresh token has expired, please sign in again',
            },
            401
          );
        }
        return fetchMock(url, init);
      })
    );

    const router = renderApp();

    expect(await screen.findByText('Login screen')).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
    expect(localStorage.getItem('isAuthenticated')).toBeNull();
    expect(await screen.findByText('Session expired')).toBeInTheDocument();
  });
});
