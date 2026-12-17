import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { note, renderSidebar, topic } from '@/test/topic-tree-utils';
import { server } from '@/test/topic-tree-mocks';

vi.mock('@/context/auth/AuthContext', async () =>
  (await import('@/test/topic-tree-mocks')).authMock()
);

vi.mock('@/context/SpaceContext', async () =>
  (await import('@/test/topic-tree-mocks')).spaceMock()
);

vi.mock('@/api/space', async () =>
  (await import('@/test/topic-tree-mocks')).spaceApiMock()
);

vi.mock('@/api/note', async () =>
  (await import('@/test/topic-tree-mocks')).noteApiMock()
);

describe('TopicTree folder expansion', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    server.content = {
      topics: [
        topic('topic-1', 'Biology', [
          note('note-nested', 'Cell structure', 'topic-1'),
        ]),
      ],
      notes: [],
    };
  });

  it("tapping a folder's expand button shows its contents without opening the folder", async () => {
    const user = userEvent.setup();
    renderSidebar();

    await user.click(
      await screen.findByRole('button', { name: 'Expand Biology' })
    );

    expect(await screen.findByText('Cell structure')).toBeInTheDocument();
    expect(screen.getByTestId('location')).toHaveTextContent(/^\/$/);
  });

  it('tapping the collapse button of an expanded folder hides its contents', async () => {
    const user = userEvent.setup();
    renderSidebar();
    await user.click(
      await screen.findByRole('button', { name: 'Expand Biology' })
    );
    await screen.findByText('Cell structure');

    await user.click(screen.getByRole('button', { name: 'Collapse Biology' }));

    await waitFor(() =>
      expect(screen.queryByText('Cell structure')).not.toBeInTheDocument()
    );
  });
});
