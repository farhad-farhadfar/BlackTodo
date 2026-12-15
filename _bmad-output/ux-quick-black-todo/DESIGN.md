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

---

# v2 — Liquid Glass (overrides the surface rules above)

Glass replaces the dual-shadow neumorphism. Tokens keep the same names so resources switch per night-config.

## Tokens (light / dark)

| Token | Light | Dark |
|---|---|---|
| `page` | #F3F4F8 | #0B0B11 |
| `glassSurface` | #B3FFFFFF (70% white) | #8C15181F (55% near-black) |
| `glassStrong` | #D9FFFFFF | #CC12141B |
| `glassStroke` | #66FFFFFF | #26FFFFFF |
| `textPrimary` | #17181F | #ECECF1 |
| `textSecondary` | #6E7180 | #9EA0AC |
| `accent` | #6B4EFF | #8E7BFF |
| `accentSoft` (chip active fill) | #4D6B4EFF | #4D8E7BFF |
| `danger` | #E5484D | #FF5C6C |
| `checkOffFill` | #99FFFFFF | #6612161C |
| `checkOffStroke` | #33000000 | #26FFFFFF |

Background: `GlassBackgroundView` paints three soft radial blobs (accent lavender, teal, pink; dimmer and desaturated in dark) on `page`. On API 31+ the view applies `RenderEffect.createBlurEffect` once — never per item.

## Surfaces

- Glass surface: `glassSurface` fill, 20dp corners, 1dp `glassStroke`. No shadow stacks (max two layers anywhere).
- FAB: oval glass + accent 1.5dp stroke. Sheet: `glassStrong`, 26dp corners. Chips: pill; selected = `accentSoft` fill + accent text.
- Checkbox: 48dp control; visible 26dp circle = `checkOffFill` + `checkOffStroke`; checked = accent fill + page-colored check.
- Overdue reminder chip: accent-tinted clock + time; not red.

