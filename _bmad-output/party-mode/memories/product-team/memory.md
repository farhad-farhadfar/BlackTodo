# Product-Team party memory

## party: product-team
### session 1 — Black Todo v2 scoping (2026-06-11)
- Participants: Mary, John, Sally, Winston, Amelia.
- Round 1 outcome: v2 = Liquid Glass restyle + dark/light themes + edit task + undo delete + filters + progress counter + new icon. Deferred: swipe-delete, reminders (later pulled back), widget, reorder, recurring.
- Round 2 outcome: reminders pulled INTO scope by the human; party accepted with three conditions — boot persistence, graceful exact-alarm/permission fallback, no silent failure. Animations added with Sally's spec (alpha/translate/scale, ≤250 ms) and Amelia's three performance rules (blur background-only once; GPU-friendly props only; ≤2 shadow layers).
- Memorable beat: John's line "either complete or nothing" about alarms — the boot receiver exists because of it. Mary pulled reminders back from defer with retention evidence.
- Agreed delivery: separate 2.0 APK alongside v1 artifact.
### session 2 — v2.1.0 scoping + visual audit (2026-06-11)
- Round 3: Sally's post-device audit (screenshots from the human) found blobs-too-loud, invisible light glass, invisible unchecked checkbox, FAB ghosting through the sheet, malformed clock glyph. Wrote DESIGN.md "v3 revision": quieter blobs (~half alpha, ~0.42 radius), dark hairline separation in light theme, deeper light accent (#5A3DF0), 95% opaque sheet, FAB hides under sheet/undo.
- Team confirmed merged scope for 2.1.0: A visual revision + B two-way swipe (left delete / right complete, ⅔ threshold, scroll wins, one-time hint) + C recurring reminders (daily/weekly/monthly anchored to start date, receiver persists+schedules next occurrence, month-end clamp, untick→first future occurrence from now) + D one-shot glass-particle celebration ("All done ✨", ≤1500 ms, once per clearing) + per-filter empty states.
- Rejected: double-tap-to-edit (conflicts with the toggle tap) — Mary's call, Sally concurred.
- Versioning call by John: everything in ONE 2.1.0 release, no double update. Still out: subtasks, widget, file export, search, reorder.
