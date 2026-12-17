import { memo, type MouseEvent } from 'react';
import { ChevronRight, Folder } from 'lucide-react';
import {
  Collapsible,
  CollapsibleContent,
  CollapsibleTrigger,
} from '@/components/ui/collapsible';
import {
  SidebarMenuAction,
  SidebarMenuButton,
  SidebarMenuItem,
  SidebarMenuSub,
  SidebarMenuSubButton,
  SidebarMenuSubItem,
} from '@/components/ui/sidebar';
import type { Topic, TopicTreeItemProps } from '@/types/topic.types';
import { TopicActions } from '../TopicActions';
import NoteTreeItem from '@/components/notes/NoteTreeItem';
import { useTopicDnd } from '@/hooks/topics/use-topic-dnd';
import { useTopicSelection } from '@/hooks/topics/use-topic-selection';
import {
  grabCursor,
  revealOnHover,
  revealOnHoverSub,
  rotateChevronWhenOpen,
} from '@/constants/const';

function TopicLabel({ topic }: { topic: Topic }) {
  return (
    <>
      <Folder
        className={topic.color ? undefined : 'text-sidebar-foreground/50'}
        style={topic.color ? { color: `#${topic.color}` } : undefined}
      />
      <span className="truncate select-none">{topic.name}</span>
    </>
  );
}

function topicRowHandlers(
  topic: Topic,
  open: boolean,
  onOpenChange: TopicTreeItemProps['onOpenChange'],
  onSelect: () => void
) {
  return {
    onClick: (event: MouseEvent) => {
      if (event.detail > 0) event.preventDefault();
      if (event.detail <= 1) onSelect();
    },
    onDoubleClick: () => onOpenChange(topic.topicId, !open),
  };
}

const TopicSubTreeItem = memo(function TopicSubTreeItem({
  topic,
  openIds,
  activePath,
  onOpenChange,
  onAddChild,
  onAddNote,
  onEdit,
  onDelete,
  onDeleteNote,
  onDeleteNoteItem,
  onRenameNoteItem,
}: TopicTreeItemProps) {
  const { rowProps, handleProps } = useTopicDnd(topic, onOpenChange);
  const { onSelect } = useTopicSelection(topic);
  const isActive = activePath?.at(-1) === topic.topicId;
  const open = openIds.has(topic.topicId);

  if (!topic.topics.length && !topic.notes.length) {
    return (
      <SidebarMenuSubItem>
        <div {...rowProps}>
          <SidebarMenuSubButton
            asChild
            isActive={isActive}
            className={`w-full pr-8 text-sidebar-foreground/80 ${grabCursor}`}
          >
            <button type="button" {...handleProps} onClick={onSelect}>
              <TopicLabel topic={topic} />
            </button>
          </SidebarMenuSubButton>
          <TopicActions
            topic={topic}
            onAddChild={onAddChild}
            onAddNote={onAddNote}
            onEdit={onEdit}
            onDelete={onDelete}
            onDeleteNote={onDeleteNote}
            className={revealOnHoverSub}
          />
        </div>
      </SidebarMenuSubItem>
    );
  }

  return (
    <Collapsible
      asChild
      open={open}
      onOpenChange={(open) => onOpenChange(topic.topicId, open)}
    >
      <SidebarMenuSubItem>
        <div {...rowProps}>
          <SidebarMenuSubButton
            asChild
            isActive={isActive}
            className={`w-full pr-14 text-sidebar-foreground/80 ${grabCursor}`}
          >
            <button
              type="button"
              {...handleProps}
              {...topicRowHandlers(topic, open, onOpenChange, onSelect)}
            >
              <TopicLabel topic={topic} />
            </button>
          </SidebarMenuSubButton>
          <CollapsibleTrigger asChild>
            <SidebarMenuAction
              aria-label={`${open ? 'Collapse' : 'Expand'} ${topic.name}`}
              className={`top-1 right-7 text-sidebar-foreground/40 ${rotateChevronWhenOpen}`}
              onPointerDown={(event) => event.stopPropagation()}
            >
              <ChevronRight className="transition-transform" />
            </SidebarMenuAction>
          </CollapsibleTrigger>
          <TopicActions
            topic={topic}
            onAddChild={onAddChild}
            onAddNote={onAddNote}
            onEdit={onEdit}
            onDelete={onDelete}
            onDeleteNote={onDeleteNote}
            className={revealOnHoverSub}
          />
        </div>
        <CollapsibleContent>
          <SidebarMenuSub className="mr-0 gap-0 pr-0">
            {topic.topics.map((child) => (
              <TopicSubTreeItem
                key={child.topicId}
                topic={child}
                openIds={openIds}
                activePath={
                  activePath?.includes(child.topicId) ? activePath : null
                }
                onOpenChange={onOpenChange}
                onAddChild={onAddChild}
                onAddNote={onAddNote}
                onEdit={onEdit}
                onDelete={onDelete}
                onDeleteNote={onDeleteNote}
                onDeleteNoteItem={onDeleteNoteItem}
                onRenameNoteItem={onRenameNoteItem}
              />
            ))}
            {topic.notes.map((note) => (
              <NoteTreeItem
                key={note.noteId}
                note={note}
                nested
                onRename={onRenameNoteItem}
                onDelete={onDeleteNoteItem}
              />
            ))}
          </SidebarMenuSub>
        </CollapsibleContent>
      </SidebarMenuSubItem>
    </Collapsible>
  );
});

const TopicTreeItem = memo(function TopicTreeItem({
  topic,
  openIds,
  activePath,
  onOpenChange,
  onAddChild,
  onAddNote,
  onEdit,
  onDelete,
  onDeleteNote,
  onDeleteNoteItem,
  onRenameNoteItem,
}: TopicTreeItemProps) {
  const { rowProps, handleProps } = useTopicDnd(topic, onOpenChange);
  const { onSelect } = useTopicSelection(topic);
  const isActive = activePath?.at(-1) === topic.topicId;
  const open = openIds.has(topic.topicId);

  if (!topic.topics.length && !topic.notes.length) {
    return (
      <SidebarMenuItem>
        <div {...rowProps}>
          <SidebarMenuButton
            {...handleProps}
            tooltip={topic.name}
            isActive={isActive}
            onClick={onSelect}
            className={`text-sidebar-foreground/80 ${grabCursor}`}
          >
            <TopicLabel topic={topic} />
          </SidebarMenuButton>
          <TopicActions
            topic={topic}
            onAddChild={onAddChild}
            onAddNote={onAddNote}
            onEdit={onEdit}
            onDelete={onDelete}
            onDeleteNote={onDeleteNote}
            className={revealOnHover}
          />
        </div>
      </SidebarMenuItem>
    );
  }

  return (
    <Collapsible
      asChild
      open={open}
      onOpenChange={(open) => onOpenChange(topic.topicId, open)}
    >
      <SidebarMenuItem>
        <div {...rowProps}>
          <SidebarMenuButton
            {...handleProps}
            tooltip={topic.name}
            isActive={isActive}
            {...topicRowHandlers(topic, open, onOpenChange, onSelect)}
            className={`pr-14 text-sidebar-foreground/80 ${grabCursor}`}
          >
            <TopicLabel topic={topic} />
          </SidebarMenuButton>
          <CollapsibleTrigger asChild>
            <SidebarMenuAction
              aria-label={`${open ? 'Collapse' : 'Expand'} ${topic.name}`}
              className={`right-7 text-sidebar-foreground/40 ${rotateChevronWhenOpen}`}
              onPointerDown={(event) => event.stopPropagation()}
            >
              <ChevronRight className="transition-transform" />
            </SidebarMenuAction>
          </CollapsibleTrigger>
          <TopicActions
            topic={topic}
            onAddChild={onAddChild}
            onAddNote={onAddNote}
            onEdit={onEdit}
            onDelete={onDelete}
            onDeleteNote={onDeleteNote}
            className={revealOnHover}
          />
        </div>
        <CollapsibleContent>
          <SidebarMenuSub className="mr-0 gap-0 pr-0">
            {topic.topics.map((child) => (
              <TopicSubTreeItem
                key={child.topicId}
                topic={child}
                openIds={openIds}
                activePath={
                  activePath?.includes(child.topicId) ? activePath : null
                }
                onOpenChange={onOpenChange}
                onAddChild={onAddChild}
                onAddNote={onAddNote}
                onEdit={onEdit}
                onDelete={onDelete}
                onDeleteNote={onDeleteNote}
                onDeleteNoteItem={onDeleteNoteItem}
                onRenameNoteItem={onRenameNoteItem}
              />
            ))}
            {topic.notes.map((note) => (
              <NoteTreeItem
                key={note.noteId}
                note={note}
                nested
                onRename={onRenameNoteItem}
                onDelete={onDeleteNoteItem}
              />
            ))}
          </SidebarMenuSub>
        </CollapsibleContent>
      </SidebarMenuItem>
    </Collapsible>
  );
});

export default TopicTreeItem;
