---
title: 'Black Todo v2.1.0 — Visual Revision, Swipe, Recurring Reminders, Celebration'
type: feature
ticket: ''
created: '2026-06-11'
status: built
baseline_revision: 'b1861bf'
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

**Traces:** none; scope approved by the human after Sally's post-device design revision and the product-team round 3.

**Problem:** (A) The shipped v2 look fails on device — blobs read as a thick pastel poster, light glass is invisible, the unchecked checkbox disappears, the FAB ghosts through the sheet, and the clock glyph is malformed. (B) Deletion has no natural gesture; (C) reminders are one-shot only; (D) the app has no emotional payoff.

**Approach:** One release, four parts, in Amelia's order — visuals first (Sally's v3 token revision in DESIGN.md), then two-way swipe with a one-time hint, then recurring reminders (daily/weekly/monthly anchored to the start date, next occurrence scheduled by the receiver, month-end clamping, untick → first future occurrence from now), then a one-shot glass-particle celebration plus per-filter empty states. Framework-only throughout; APK delivered as version 2.1.0 and pushed to GitHub.

**Success signal:** `scripts/build_apk.sh` produces `dist/BlackTodo-2.1.0-debug.apk` (versionCode 3) that verifies, installs over v2, and shows every scope row.

## Boundaries & Constraints

**Always:**
- INV-1: Existing v2 data (JSON without `repeat`) loads unchanged; new field defaults to none.
- INV-2: Reminders (incl. recurring) survive reboot; receiver re-schedules future occurrences.
- INV-3: No new runtime library; framework APIs only (minSdk 26).
- INV-4: No per-item blur; the celebration particles animate alpha/translate only and self-remove.
- INV-5: Animations ≤ 250 ms except the one-shot celebration (≤ 1500 ms, self-terminating).
- INV-6: Vertical scrolling always wins over a swipe gesture; a swipe never fires unless horizontal motion dominates from the start.

**Never:**
- No subtasks, widgets, file export, search, manual reorder (deferred).
- No animation loops or idle particle motion.
- No dynamic per-row tinting during view recycling.

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| REQ-A1 | Glass on device | Any screen, both themes | Surfaces separated by hairline; unchecked checkbox visible; no FAB ghost under sheet | None |
| REQ-B1 | Swipe left past ⅔ | Horizontal drag on a row | Row deletes (with undo bar) | Vertical scroll wins; short swipes spring back |
| REQ-B2 | Swipe right past ⅔ | Horizontal drag | Row toggles done | Same guards |
| REQ-B3 | First-run hint | Fresh install, no swipe yet | Hint chip under filters until the first completed swipe | Hidden forever after |
| REQ-C1 | Recurring reminder fires | daily/weekly/monthly task at remindAt | Notification posts AND next occurrence is scheduled and persisted | Task done/deleted/edited → skip |
| REQ-C2 | Month-end | Monthly task on the 31st | Next occurrence clamps to the last day of shorter months | No crash |
| REQ-C3 | Untick a recurring task | Toggle done→undone after its time passed | Next future occurrence from now is scheduled and persisted | None |
| REQ-D1 | Clear the list | Last task toggled done (total > 0) | One-shot particle celebration ≤ 1500 ms + "All done ✨" subtitle | No repeat until the list leaves the all-done state |

</frozen-after-approval>

## Code Map

- `GlassBackgroundView.kt` — blob radii 0.40–0.45, blur 24 (part A)
- `values/colors.xml` + `values-night/colors.xml` — v3 tokens (part A)
- `ic_clock.xml` redrawn; NEW `ic_repeat.xml` (part A/C)
- `Task.kt` + `TaskRepository.kt` — `repeat` field (part C)
- `AlarmHelper.kt` — `Repeat` enum + `nextOccurrence()` (Calendar month-clamping)
- `AlarmReceiver.kt` — on fire with repeat: persist next remindAt + reschedule (part C)
- `MainActivity.kt` — swipe gesture + hint chip, repeat selector in sheet, FAB hide on sheet open, celebration trigger (parts B/C/D)
- NEW `ParticleView.kt` (part D)
- `TaskAdapter.kt` + `item_task.xml` — repeat badge next to reminder time (part C)
- `sheet_add.xml` — repeat row (part C); `activity_main.xml` — hint chip + particle overlay (parts B/D)
- `values/strings.xml` — swipe hint, repeat labels, all-done
- `scripts/build_apk.sh` — versionCode 3, versionName 2.1.0, output `BlackTodo-2.1.0-debug.apk`

## Tasks & Acceptance

**Execution:**
- [x] Sally's v3 design revision written to DESIGN.md; party round 3 confirmed; human approved
- [x] Part A — tokens/background/checkbox/sheet/clock glyph
- [x] Part B — swipe gesture, hint chip, strings
- [x] Part C — repeat field, scheduling chain, sheet selector, row badge
- [x] Part D — ParticleView, celebration trigger, all-done subtitle
- [x] Build 2.1.0, verify, quick review + patches
- [x] Deliver APK, commit, push

**Acceptance Criteria:**
- REQ-A1: WHEN any screen renders, the system shall show hairline-separated glass surfaces with a visible unchecked checkbox and no ghosting under the sheet.
- REQ-B1/B2: WHEN a row is swiped past two-thirds of its width, the system shall delete (left) or toggle (right) it, guarded by INV-6.
- REQ-C1: WHEN a recurring reminder fires, the system shall notify and persist+schedule the next occurrence.
- REQ-C3: WHEN a passed-time recurring task is un-ticked, the system shall schedule its first future occurrence from now.
- REQ-D1: WHEN the list first becomes all-done, the system shall play one particle celebration and show "All done ✨".

## Implementation Notes

- (to be appended during implementation)

## Plan Change Log

- review-quick pass 1 (no loopback; one patch): Trigger — swipe-delete double animation (spring-back ran before the removal animation, reading as two motions). Amended — on a passed left-swipe, `onDelete` animates directly from the finger position; spring-back only for the toggle path and failed swipes. Known-bad state avoided — double-motion delete. KEEP — gesture guard order (vertical scroll wins before activation), the repeat anchor math in `AlarmHelper.nextOccurrence`, receiver-side persist-then-schedule of the next occurrence, and the one-shot ParticleView self-termination.

## Review Triage Log

- Verdicts: high 0 / medium 0 / low 2 / false 0 / maybe-false 0. Reviewer: quick lens (by inspection in-session; no subagent platform — fallback HALT waived per standing delegation).
- FINDING swipe-delete double motion — verdict low — route patch — fixed as logged above.
- FINDING SOFT_INPUT_ADJUST_RESIZE deprecation — verdict low — route defer — deprecated on API 30+, still the only framework-wide mechanism that works across 26–34 without WindowInsets layout plumbing; no user-visible harm. Not fixed (fix cost outweighs benefit for this pipeline).

## Design Notes

- Swipe mechanics: OnTouchListener on the ListView; DOWN records row+task via `pointToPosition`; MOVE activates only when |dx| > 24dp and |dx| > 1.5·|dy|; translation follows the finger clamped to ±0.75 width; background swaps `swipe_left/swipe_right` drawables; UP past ⅔ fires the action after a spring-back, else just springs back.
- Recurrence math lives in one place (`AlarmHelper.nextOccurrence`) using `Calendar`, which clamps month-end dates natively; the receiver writes the new `remindAt` back to prefs before scheduling so BOOT re-scheduling stays truthful.
- Particles: 42 one-shot drops, colors = accent + blob hues (solid variants `celebration_*`), time-based velocity, gone by 1500 ms.

## Verification

**Commands:**
- `bash scripts/build_apk.sh` -- expected: `dist/BlackTodo-2.1.0-debug.apk`, verify v2+v3 true, versionName 2.1.0
- `tools/aapt2 dump badging` -- expected: versionCode 3, same permissions, receivers intact

**Manual checks:**
- dex contains ParticleView, BootReceiver, AlarmReceiver; zip sanity; JSON round-trip with repeat field.
