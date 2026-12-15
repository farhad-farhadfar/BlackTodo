# EXPERIENCE.md — Black Todo

Interaction contract. One screen, one job: capture and finish tasks.

## Flows

### Add a task
- The only persistent action: a circular raised FAB bottom-right.
- Tap FAB → bottom sheet (raised surface, 24dp corners) with an autofocus text field and a "Add" button.
- Empty or whitespace-only input: Add button disabled, no error banner.
- Confirm (button or IME action) → sheet closes, task prepends to list unchecked.

### Complete / uncomplete
- Tap the row's checkbox (or the row itself): toggles done. Checked rows show strikethrough dimmed text — no reordering on toggle (order is stable, newest first).
- No confirmation; completing is always reversible.

### Delete
- Trash icon at row end. One tap deletes immediately (matching the frozen boundary: delete acts immediately, no undo).

### Empty state
- No tasks: centered `textSecondary` message — "Nothing here yet. Tap + to add your first task." — inside a quiet inset surface.

## Edge states
- Very long task text wraps to max 3 lines with ellipsis; full text via tap-to-expand not needed (deleting/re-adding covers it).
- App killed and relaunched: identical list, order, and checked states (INV-1).
- Screen rotation: state survives (state lives in the repository, not the Activity).

## What is deliberately NOT here
- No categories, due dates, search, or sync — this is a capture-and-finish list.
- No onboarding: the FAB and empty state explain themselves.
