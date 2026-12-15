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

---

# v3 — Visual revision after on-device audit (supersedes the v2 tokens above)

Audit of real screenshots showed: background blobs reading as a thick pastel poster, glass surfaces invisible on the light page (white-on-white, white hairline), an invisible unchecked checkbox, the FAB ghosting through the translucent sheet, and a malformed clock glyph.

## Background (hero = page, blobs whisper)

- Blobs shrink and quiet: radius ≈ 0.42–0.45 of the larger dimension; alphas roughly halved.
- Light: `blob_1 #337C5CFF`, `blob_2 #2B4CC9F0`, `blob_3 #24F72585` on `page #F6F7FB`.
- Dark: `blob_1 #2E7C5CFF`, `blob_2 #264CC9F0`, `blob_3 #1AF72585` on `page #0B0B11`.
- One-time RenderEffect blur (API 31+) stays, radius 24.

## Glass tokens (final)

| Token | Light | Dark |
|---|---|---|
| `page` | #F6F7FB | #0B0B11 |
| `glass_surface` | #D9FFFFFF (85%) | #A61A1D26 (65%) |
| `glass_strong` | #F2FFFFFF (95%) | #F014161E (94%) |
| `glassStroke` | #26000000 (dark hairline — separation on a light page) | #40FFFFFF |
| `textPrimary` | #17181F | #EFEFF4 |
| `textSecondary` | #5F6270 | #A6A8B4 |
| `textChecked` | #A9ACB8 | #5C5C66 |
| `accent` | #5A3DF0 (deeper: contrast on light glass) | #9C8BFF |
| `accentSoft` | #335A3DF0 | #4D9C8BFF |
| `danger` | #D63742 | #FF5C6C |
| `checkOffFill` | #66EBEDF4 | #4D242833 |
| `checkOffStroke` | #33000000 | #40FFFFFF |

## Surfaces

- Separation comes from the hairline + slightly reduced translucency, never from shadow stacks.
- FAB: `glassSurface` + 1.5dp accent stroke; icon `textPrimary`. It hides (scale+fade) whenever the sheet or the undo bar is open.
- Sheet: `glassStrong` (near-opaque) so nothing behind ghosts through; scrim 0.5.
- Checked circle: accent fill + `page`-colored check; unchecked circle now visible in both themes.

## Glyphs

- `ic_clock` redrawn: stroked circle + hands (no filled ring); 16/13dp usages tint via attribute color.
- `ic_bell` (notification), `ic_sun`, `ic_moon` unchanged.

