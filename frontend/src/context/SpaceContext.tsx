import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from 'react';
import type { Space, SpaceContextType } from '@/types/space.types';
import { Outlet } from 'react-router';
import { useSpaces } from '@/hooks/use-space';
import { useAuth } from '@/context/auth/AuthContext';
import { ACTIVE_SPACE_KEY } from '@/lib/space';
import { NoteTabsProvider } from '@/context/NoteTabsContext';

const SpaceContext = createContext<SpaceContextType | null>(null);

export function SpaceProvider() {
  const { accessToken } = useAuth();
  const { data, isLoading, error, isError, refetch } = useSpaces(accessToken);

  const [selectedId, setSelectedId] = useState(() =>
    localStorage.getItem(ACTIVE_SPACE_KEY)
  );

  const spaces = data?.content;

  const selectSpace = useCallback((space: Space) => {
    setSelectedId(space.spaceId);
    localStorage.setItem(ACTIVE_SPACE_KEY, space.spaceId);
  }, []);

  const clearSelectedSpace = useCallback(() => {
    localStorage.removeItem(ACTIVE_SPACE_KEY);
    setSelectedId(null);
  }, []);

  const activeSpace =
    spaces?.find((space) => space.spaceId === selectedId) ??
    spaces?.[0] ??
    null;

  useEffect(() => {
    if (activeSpace && activeSpace.spaceId !== selectedId) {
      selectSpace(activeSpace);
    }
  }, [activeSpace, selectedId, selectSpace]);

  const value = useMemo(
    () => ({
      activeSpace,
      selectSpace,
      clearSelectedSpace,
      data,
      isLoading,
      error,
      isError,
      refetch,
    }),
    [
      activeSpace,
      selectSpace,
      clearSelectedSpace,
      data,
      isLoading,
      error,
      isError,
      refetch,
    ]
  );

  return (
    <SpaceContext value={value}>
      <NoteTabsProvider spaceId={activeSpace?.spaceId}>
        <Outlet />
      </NoteTabsProvider>
    </SpaceContext>
  );
}

export function useSpace() {
  const context = useContext(SpaceContext);

  if (!context) {
    throw new Error('useSpace must be used within an SpaceProvider');
  }

  return context;
}
