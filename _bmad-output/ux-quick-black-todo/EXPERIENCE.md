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

---

# v2 — interactions added

## Filters
- Header chips: All / Active / Done. Selecting shows the subset with a staggered entry animation (≤250 ms). Toggling done inside a filtered view applies to the master list; the row leaves the filtered view.

## Edit
- Long-press a row opens the add sheet in edit mode, pre-filled with text and reminder; button reads "Save". Edit keeps id and position.

## Undo delete
- Delete is immediate; a glass bar slides up from the bottom with "Task deleted" + "Undo" for ~4 s. Undo restores at the original index (and its alarm if it was in the future). A second delete replaces the pending undo.

## Reminders
- The add/edit sheet has a Reminder row: clock icon + "None" or the picked date/time. Tap → framework date then time picker; X clears. Setting a reminder on Android 13+ asks for POST_NOTIFICATIONS; if denied, a toast says the reminder is saved but silent. Rows with a reminder show clock + time; overdue undone rows tint it accent.
- Marking a task done cancels its alarm; un-toggling re-schedules if still in the future.

## Progress + theme
- Under the title: "N of M done", updates on every change.
- The header button flips light/dark (recreates the activity); long-press returns to system-follow.

## Motion
- Rows enter with a fade + small vertical drop; deleting melts the row out; the sheet rises with a soft overshoot; the undo bar slides up; the checkbox pops briefly on toggle. Everything is alpha/translate/scale only, ≤ 250 ms.
- No onboarding: the FAB and empty state explain themselves.
