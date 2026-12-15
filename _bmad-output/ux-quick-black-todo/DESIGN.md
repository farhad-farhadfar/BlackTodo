# DESIGN.md — Black Todo (Black Neumorphism)

Design contract for the Android to-do list. Dark "black morphism": soft dual shadows carved into a near-black page.

## Theme tokens

| Token | Value | Use |
|---|---|---|
| `page` | #0E0E11 | App background |
| `surface` | #15151A | Cards, FAB, dialog background |
| `surfaceHighlight` | #1F1F26 | Top-left inner highlight |
| `surfaceShadow` | #050507 | Bottom-right inner shadow |
| `textPrimary` | #E8E8EE | Body text |
| `textSecondary` | #8A8A96 | Hints, timestamps |
| `textChecked` | #55555F | Completed task text (strikethrough) |
| `accent` | #7C5CFF | Primary action, checked state ring |
| `accentSoft` | #2B2440 | Checked track fill |
| `danger` | #FF5C6C | Delete affordance on press |

## Surfaces

- Page: flat `page`, no gradient.
- Raised (default): `surface` fill, corner radius 18dp; dual soft shadow simulated with two offset layers — light from top-left (`surfaceHighlight` at 1px offset, 6dp blur feel), dark to bottom-right (`surfaceShadow`).
- Pressed/inset: same fill pulled inward — inner top shadow layer dark, inner bottom highlight layer light (inverted), corner radius 14dp.
- FAB (add button): circular raised surface, accent ring stroke 1.5dp on focus, plus icon `textPrimary`.

## Typography

- System sans (Roboto), no custom fonts.
- Screen title: 22sp, `textPrimary`, weight 600.
- Task text: 16sp `textPrimary`; when checked: 16sp `textChecked` + strikethrough.
- Empty-state: 15sp `textSecondary`, centered.

## Spacing & shape

- Screen padding: 20dp. Card list row spacing: 12dp. Card inner padding: 16dp vertical, 18dp horizontal.
- Corner language: everything rounded — cards 18dp, FAB 50% circle, dialog 24dp.
- Touch targets ≥ 48dp (checkbox and delete are 48dp).

## States

- Checkbox: unchecked = inset dark circle; checked = accent filled circle with check mark `page`.
- Delete icon: `textSecondary`; pressed → `danger`.
- Long list rows recycle: neumorphic background lives in the row layout, never re-tinted per position.
