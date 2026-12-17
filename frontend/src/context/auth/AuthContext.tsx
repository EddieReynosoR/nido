import type { CSSProperties } from 'react';
import type {
  AuthStatus,
  AuthContextType,
  LoginRequest,
} from '@/types/auth.types';
import {
  createContext,
  useState,
  useEffect,
  useContext,
  useRef,
  useCallback,
} from 'react';
import { useLogin } from '@/hooks/use-login';
import { useCsrf } from '@/hooks/use-csrf';
import { useLogout } from '@/hooks/use-logout';
import { useDemo } from '@/hooks/use-demo';
import { errorToast } from '@/lib/toast';
import {
  isValidTokenResponse,
  getCookie,
  isAuthenticated,
  isDemoSession,
} from '@/lib/auth';
import { useRefreshToken } from '@/hooks/use-refresh-token';
import { Outlet, useLocation, useNavigate } from 'react-router';
import { toast, Toaster } from 'sonner';
import { ACTIVE_SPACE_KEY } from '@/lib/space';
import { AUTHENTICATED_KEY, DEMO_SESSION_KEY } from '@/constants/const';
import { ApiError } from '@/lib/http';
import { useQueryClient } from '@tanstack/react-query';
import {
  useAccountUnavailableHandler,
  useExpiredTokenHandler,
} from '@/context/QueryProviderContext';

const AuthContext = createContext<AuthContextType | null>(null);

export function AuthProvider() {
  const [accessToken, setAccessToken] = useState<string | null>(null);
  const [csrfToken, setCsrfToken] = useState<string | undefined>(
    getCookie('XSRF-TOKEN')
  );
  const [status, setStatus] = useState<AuthStatus>('loading');

  const location = useLocation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const from = location.state?.from?.pathname ?? '/';

  const { mutate: getCsrf } = useCsrf();
  const { mutateAsync: refreshTokenAsync } = useRefreshToken();
  const { mutate: executeLogin, isPending: isLogin } = useLogin();
  const { mutate: executeLogout } = useLogout();
  const { mutate: executeDemo, isPending: isStartingDemo } = useDemo();

  const finishLogout = useCallback(() => {
    localStorage.removeItem(AUTHENTICATED_KEY);
    localStorage.removeItem(DEMO_SESSION_KEY);
    localStorage.removeItem(ACTIVE_SPACE_KEY);
    setAccessToken(null);
    navigate('/login');
    setStatus('guest');
  }, [navigate]);

  useAccountUnavailableHandler(finishLogout);

  const login = (request: LoginRequest) => {
    executeLogin(request, {
      onSuccess: (data) => {
        if (!isValidTokenResponse(data)) {
          toast.error('Login response invalid', {
            description: 'Login response was invalid, please try again',
            position: 'bottom-right',
          });
          return;
        }

        localStorage.removeItem(DEMO_SESSION_KEY);
        localStorage.setItem(AUTHENTICATED_KEY, 'true');
        setAccessToken(data.accessToken);
        setStatus('authed');
        navigate(from);
      },
      onError: (error) => {
        errorToast({ id: 'auth-login-error', error });
      },
    });
  };

  const startDemo = () => {
    if (!csrfToken) return;

    executeDemo(csrfToken, {
      onSuccess: (data) => {
        if (!isValidTokenResponse(data)) {
          toast.error('Demo response invalid', {
            description: 'Demo response was invalid, please try again',
            position: 'bottom-right',
          });
          return;
        }

        queryClient.removeQueries();
        localStorage.removeItem(ACTIVE_SPACE_KEY);
        localStorage.setItem(AUTHENTICATED_KEY, 'true');
        localStorage.setItem(DEMO_SESSION_KEY, 'true');
        setAccessToken(data.accessToken);
        setStatus('authed');
        navigate('/');
      },
      onError: (error) => {
        errorToast({ id: 'auth-demo-error', error });
      },
    });
  };

  const logout = () => {
    if (!accessToken) {
      toast.error('User not authenticated', {
        description: "There's no authenticated user.",
        position: 'bottom-right',
      });
      return;
    }

    executeLogout(csrfToken!, {
      onSuccess: () => {
        if (isDemoSession()) {
          errorToast({
            id: 'demo-ended',
            error: new Error('Demo ended'),
            title: 'Your demo has ended',
            customMessage: 'Start a new demo or sign in to continue.',
          });
        }
        finishLogout();
      },
      onError: (error) => {
        errorToast({
          id: 'auth-logout-error',
          error,
          title: 'Could not log out',
        });
        finishLogout();
      },
    });
  };

  const refreshSession = useCallback(
    (token: string) => {
      const run = () => refreshTokenAsync(token);
      const refreshPromise =
        'locks' in navigator
          ? navigator.locks.request('nido-auth-refresh', run)
          : run();

      return refreshPromise
        .then((data) => {
          if (!isValidTokenResponse(data)) {
            finishLogout();
            return;
          }

          setAccessToken(data.accessToken);
          setStatus('authed');
        })
        .catch((error: Error) => {
          if (
            isDemoSession() &&
            error instanceof ApiError &&
            (error.code === 'refresh_token_expired' ||
              error.code === 'refresh_token_invalid')
          ) {
            errorToast({
              id: 'demo-ended',
              error,
              title: 'Your demo has ended',
              customMessage: 'Start a new demo or sign in to continue.',
            });
          } else if (!(
            error instanceof ApiError && error.code === 'account_unavailable'
          )) {
            errorToast({ id: 'auth-refresh-error', error });
          }
          finishLogout();
        });
    },
    [refreshTokenAsync, finishLogout]
  );

  const isRenewing = useRef(false);

  const renewSession = useCallback(() => {
    if (!csrfToken || isRenewing.current) return;
    isRenewing.current = true;
    refreshSession(csrfToken).finally(() => {
      isRenewing.current = false;
    });
  }, [csrfToken, refreshSession]);

  useExpiredTokenHandler(renewSession);

  useEffect(() => {
    if (!accessToken) return;
    queryClient.refetchQueries({
      predicate: (query) => query.state.status === 'error',
    });
  }, [accessToken, queryClient]);

  useEffect(() => {
    const onStorage = (event: StorageEvent) => {
      if (event.key !== AUTHENTICATED_KEY) return;

      if (event.newValue === null) {
        finishLogout();
      } else if (event.newValue === 'true' && csrfToken) {
        refreshSession(csrfToken);
      }
    };

    window.addEventListener('storage', onStorage);
    return () => window.removeEventListener('storage', onStorage);
  }, [finishLogout, refreshSession, csrfToken]);

  const refreshAttempted = useRef(false);

  useEffect(() => {
    if (!csrfToken) {
      getCsrf(undefined, {
        onSuccess: () => {
          const token = getCookie('XSRF-TOKEN');
          if (!token) {
            toast.error('Security error', {
              description:
                'Could not initialize a secure session. Please reload the page.',
              position: 'bottom-right',
            });

            setStatus('guest');
            return;
          }
          setCsrfToken(token);
        },
        onError: (error) => {
          errorToast({ error, title: 'Security Error' });
          setStatus('guest');
        },
      });
      return;
    }

    if (!isAuthenticated()) {
      setStatus('guest');
      return;
    }

    if (refreshAttempted.current) return;
    refreshAttempted.current = true;

    refreshSession(csrfToken);
  }, [getCsrf, refreshSession, csrfToken]);

  return (
    <AuthContext
      value={{
        accessToken,
        status,
        login,
        logout,
        startDemo,
        canStartDemo: !!csrfToken,
        isStartingDemo,
        isLogin,
      }}
    >
      <Outlet />
      <Toaster
        style={
          {
            '--normal-bg': 'var(--popover)',
            '--normal-text': 'var(--popover-foreground)',
            '--normal-border': 'var(--border)',
            '--border-radius': 'var(--radius)',
          } as CSSProperties
        }
      />
    </AuthContext>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);

  if (context === null) {
    throw new Error('useAuth must be used within an AuthProvider');
  }

  return context;
}
