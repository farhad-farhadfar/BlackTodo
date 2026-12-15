---
title: 'Black Todo v2 — Liquid Glass, Themes, Reminders, Animations'
type: feature
ticket: ''
created: '2026-06-11'
status: built
baseline_revision: '8e47931'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: []
review_loop_iteration: 0
context:
  - _bmad-output/ux-quick-black-todo/DESIGN.md
  - _bmad-output/ux-quick-black-todo/EXPERIENCE.md
  - _bmad-output/party-mode/memories/product-team/memory.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** none (freeform; scope agreed in the BMad product-team party round 2, approved by the human)

**Problem:** v1 has no way to fix a typo, no reminders, a busy unfiltered list, no light mode, and a static neumorphic look the user wants replaced with liquid glass.

**Approach:** Restyle to Liquid Glass (translucent surfaces over soft gradient blobs; no per-item runtime blur), add automatic (system) + manual dark/light theming via `values-night` + `attachBaseContext` config override, and add: edit task (long-press), undo delete, filter tabs (All/Active/Done), progress counter, per-task reminders (AlarmManager + notification + boot persistence), fluid GPU-friendly animations, and a matching glass launcher icon. Framework-only pipeline unchanged; APK delivered as version 2.0.

**Success signal:** `scripts/build_apk.sh` produces `dist/BlackTodo-2.0-debug.apk` that verifies and installs as an update over v1, with every scope row observable in the UI.

## Boundaries & Constraints

**Always:**
- INV-1: Persistence continues to round-trip through the existing SharedPreferences JSON; old v1 data (no `remindAt` field) loads without crash or data loss.
- INV-2: Reminders survive a reboot (BOOT_COMPLETED receiver re-schedules all future, not-done reminders).
- INV-3: The app adds no new runtime library; everything stays framework API (minSdk 26).
- INV-4: No per-frame or per-item blur; blur (API 31+) applies once to the background layer only; falls back gracefully on API 26–30.
- INV-5: Animations only animate alpha / translation / scale (GPU-friendly), ≤ 250 ms.
- INV-6: Light and dark are both first-class: resources resolve per system night config, and the in-app toggle overrides it (`setTheme`-free, config-context based).

**Never:**
- No swipe gestures, widgets, manual reordering, or recurring tasks (deferred by agreement).
- No WorkManager / JobScheduler — plain AlarmManager + receivers.
- No third-party date/time pickers — framework dialogs.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| REQ-01 | Edit task | Long-press a row | Sheet opens with current text and reminder; Save updates text/reminder, keeps position and id | Empty text: Save disabled |
| REQ-02 | Undo delete | Delete a task | Row animates out, glass undo bar slides up with "Undo"; tapping restores at the original index; auto-dismisses after ~4 s | New delete while bar visible: replaces pending undo with the newest one |
| REQ-03 | Filters | Tap All / Active / Done chips | List shows the matching subset with a staggered entry animation; empty subset shows empty state | Toggling done in a filtered view applies to the master list |
| REQ-04 | Set reminder | In add/edit sheet pick date+time | Chip shows formatted time; alarm scheduled; notification fires at that time | Past time: ignored (no alarm), chip still set? — no: sheet rejects a past pick by scheduling nothing and clearing |
| INV-2 | Reboot | Set reminder, reboot device | Boot receiver re-schedules all future undone reminders | Corrupt JSON: no crash, no alarms |
| INV-1 | v1 data upgrade | Install v2 over v1 with existing tasks | All tasks load with reminder = none | Corrupt JSON → empty list, no crash |
| INV-4 | Old device (API 28) | Run on Android 9 | Glass surfaces render without blur; no crash, no reference to API-31 classes on that path | Guarded by version checks |
| INV-6 | Theme toggle | Tap theme button | Light↔dark flips immediately (activity recreate); long-press returns to system-follow | No crash on recreate |

</frozen-after-approval>

## Code Map

- `app/src/main/java/com/blacktodo/Task.kt` — add `remindAt: Long = 0`
- `TaskRepository.kt` — persist `remindAt`; v1 JSON loads with default 0
- `TaskAdapter.kt` — glass row, reminder chip (clock + time, accent when overdue), callbacks by id
- `MainActivity.kt` — filters, undo bar, edit sheet, progress counter, theme toggle, animations, POST_NOTIFICATIONS + exact-alarm hints
- NEW `AlarmHelper.kt` — channel, schedule/cancel (exact-when-allowed), PendingIntent by task id
- NEW `AlarmReceiver.kt` — posts notification; skips if task done/edited/deleted
- NEW `BootReceiver.kt` — re-schedules on boot
- NEW `GlassBackgroundView.kt` — three soft radial-gradient blobs; RenderEffect blur (API 31+) once
- `res/values/colors.xml` → light tokens; NEW `res/values-night/colors.xml` → dark tokens (same names)
- `res/values/themes.xml` (Material.Light parent, light status bar) + `res/values-night/themes.xml` (Material dark parent)
- Drawables: glass surface/fab/sheet/button, chip selectors, `ic_bell`, `ic_clock`, `ic_sun`, `ic_moon`, `ic_clear`, new `ic_launcher_fg`
- NEW `res/anim/item_fall_in.xml`, `sheet_in.xml`, `sheet_out.xml` + `SheetDialog` style
- `scripts/build_apk.sh` — versionCode 2 / versionName 2.0, output `dist/BlackTodo-2.0-debug.apk`

## Tasks & Acceptance

**Execution:**
- [x] Plan + party consensus recorded; DESIGN/EXPERIENCE v2 sections appended
- [x] Tokens & themes — colors light/night, themes light/night, glass drawables, chip selectors, anims, glass icon
- [x] Reminders — Task/TaskRepository fields, AlarmHelper, AlarmReceiver, BootReceiver, manifest permissions, sheet reminder UI, overdue/reminder row chip
- [x] Interactions — filters, undo bar, edit via long-press, progress counter, theme toggle
- [x] Animations — row enter/remove, checkbox pop, sheet, undo bar, filter stagger (INV-5 rules)
- [x] Build v2 APK, verify (badging + apksig + zip sanity)
- [x] Review (quick lens), triage, patches
- [x] Deliver `dist/BlackTodo-2.0-debug.apk`, commit

**Acceptance Criteria:**
- REQ-01: WHEN the user long-presses a row, the system shall open the edit sheet pre-filled and persist edits on Save.
- REQ-02: WHEN the user deletes a task, the system shall offer undo for ~4 s and restore the task at its original index on demand.
- REQ-03: WHEN the user selects a filter chip, the system shall show only the matching tasks with a staggered entry animation.
- REQ-04: WHEN the user sets a future date+time reminder, the system shall post a notification at that time unless the task was completed, deleted, or edited beforehand.
- INV-2: WHEN the device reboots, the system shall re-schedule every future, not-done reminder.
- INV-6: WHEN the theme button is tapped, the system shall flip light/dark immediately without losing state.

## Implementation Notes

- Empty after implementation.

## Plan Change Log

- review-quick pass 1 (no loopback; patches applied in place): Trigger — three verified quick-lens findings: checkbox-pop animation was applied before `notifyDataSetChanged` re-bound views (pop vanished instantly); exact-alarm hint toast only fired on the add path, not on edit-save; the add sheet could be covered by the keyboard. Amended — pop moved after rebind, hint fires whenever a reminder is set (add or edit), dialog window gets SOFT_INPUT_ADJUST_RESIZE. Known-bad state avoided — animation/UX regressions in the shipped build. KEEP — the v2 glass token set (single names resolved per night-config), the attachBaseContext theme override, the id-based adapter callbacks, AlarmHelper's exact-when-allowed strategy, and the direct build pipeline.

## Review Triage Log

- Verdicts: high 0 / medium 1 / low 2 / false 0 / maybe-false 0. Reviewer: quick lens (by inspection in-session; no subagent platform — fallback HALT waived per the human's standing delegation).
- FINDING pop-order — verdict medium — route patch — checkbox scale animation ran before `replaceList` re-bound views, so the pop was wiped instantly. Verified against MainActivity.onToggle order. Fixed by reordering.
- FINDING exact-hint-edit — verdict low — route patch — hint only fired on add; editing a task with a reminder skipped it. Fixed in the edit-save path.
- FINDING keyboard-over-sheet — verdict low — route patch — no soft-input mode on the dialog window; input could be covered. Fixed with SOFT_INPUT_ADJUST_RESIZE.

## Design Notes

- Glass recipe (framework-only): translucent fill (`glass_surface`, ~60–70% alpha) + 1dp light stroke + 20–24dp corners; blobs baked into `GlassBackgroundView` as three large radial gradients so translucency alone reads as glass — genuinely lighter than per-surface blur.
- Theme override trick: `attachBaseContext` wraps the base context with `createConfigurationContext` forcing `UI_MODE_NIGHT_YES/NO` from prefs — works on all supported APIs without AndroidX.
- Alarm exactness: API ≥ 31 → `canScheduleExactAlarms()`; true → `setExactAndAllowWhileIdle`, false → `setAndAllowWhileIdle` + one-time hint toast; API < 31 → exact always allowed.
- Notification dedup: receiver re-reads prefs and skips when the task is done, deleted, or its `remindAt` changed.

## Verification

**Commands:**
- `bash scripts/build_apk.sh` -- expected: BUILD completes; `dist/BlackTodo-2.0-debug.apk` exists; Signer verify prints verified=true v2=true v3=true
- `tools/aapt2 dump badging dist/BlackTodo-2.0-debug.apk` -- expected: versionName='2.0', permissions POST_NOTIFICATIONS/SCHEDULE_EXACT_ALARM/RECEIVE_BOOT_COMPLETED, receivers present

**Manual checks:**
- arsc still stored+aligned; zip testzip None; dex contains AlarmReceiver/BootReceiver classes
