import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
} from 'react';
import {
  MutationCache,
  QueryCache,
  QueryClient,
  QueryClientProvider,
  type Mutation,
} from '@tanstack/react-query';
import { Outlet } from 'react-router';
import { ApiError } from '@/lib/http';
import { errorToast } from '@/lib/toast';
import { DEMO_SESSION_KEY, LOGIN_MUTATION_KEY } from '@/constants/const';

type RegisterHandler = (handler: () => void) => () => void;

const AccountUnavailableContext = createContext<RegisterHandler | null>(null);
const ExpiredTokenContext = createContext<RegisterHandler | null>(null);

export default function QueryProviderContext() {
  const [listeners] = useState(() => new Set<() => void>());
  const [expiredTokenListeners] = useState(() => new Set<() => void>());

  const registerExpiredToken = useCallback<RegisterHandler>(
    (handler) => {
      expiredTokenListeners.add(handler);
      return () => {
        expiredTokenListeners.delete(handler);
      };
    },
    [expiredTokenListeners]
  );

  const notifyExpiredToken = useCallback(() => {
    expiredTokenListeners.forEach((listener) => listener());
  }, [expiredTokenListeners]);

  const register = useCallback<RegisterHandler>(
    (handler) => {
      listeners.add(handler);
      return () => {
        listeners.delete(handler);
      };
    },
    [listeners]
  );

  const notifyAccountUnavailable = useCallback(() => {
    listeners.forEach((listener) => listener());
  }, [listeners]);

  const [queryClient] = useState(() => {
    let handled = false;

    const onMutationSuccess = (
      _data: unknown,
      _variables: unknown,
      _result: unknown,
      mutation: Mutation<unknown, unknown, unknown, unknown>
    ) => {
      if (mutation.options.mutationKey === LOGIN_MUTATION_KEY) {
        handled = false;
      }
    };

    const onError = (error: Error) => {
      if (error instanceof ApiError && error.code === 'expired_token') {
        notifyExpiredToken();
        return;
      }

      if (
        error instanceof ApiError &&
        error.code === 'account_unavailable' &&
        !handled
      ) {
        handled = true;
        if (localStorage.getItem(DEMO_SESSION_KEY) === 'true') {
          errorToast({
            id: 'demo-ended',
            error,
            title: 'Your demo has ended',
            customMessage: 'Start a new demo or sign in to continue.',
          });
        } else {
          errorToast({
            id: 'account-unavailable',
            error,
            title: 'Your account is no longer available',
          });
        }
        notifyAccountUnavailable();
        client.clear();
      }
    };

    const client: QueryClient = new QueryClient({
      defaultOptions: {
        queries: {
          retry: (count, error) =>
            !(error instanceof ApiError && error.status === 401) && count < 3,
        },
      },
      queryCache: new QueryCache({ onError }),
      mutationCache: new MutationCache({
        onError,
        onSuccess: onMutationSuccess,
      }),
    });

    return client;
  });

  return (
    <QueryClientProvider client={queryClient}>
      <AccountUnavailableContext value={register}>
        <ExpiredTokenContext value={registerExpiredToken}>
          <Outlet />
        </ExpiredTokenContext>
      </AccountUnavailableContext>
    </QueryClientProvider>
  );
}

export function useAccountUnavailableHandler(handler: () => void) {
  const register = useContext(AccountUnavailableContext);

  if (register === null) {
    throw new Error(
      'useAccountUnavailableHandler must be used within a QueryProviderContext'
    );
  }

  useEffect(() => register(handler), [register, handler]);
}

export function useExpiredTokenHandler(handler: () => void) {
  const register = useContext(ExpiredTokenContext);

  if (register === null) {
    throw new Error(
      'useExpiredTokenHandler must be used within a QueryProviderContext'
    );
  }

  useEffect(() => register(handler), [register, handler]);
}
