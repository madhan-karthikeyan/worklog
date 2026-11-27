# Worklog visual redesign — accepted direction

Date: 2026-11-27. Status: implementation active; device verification pending.

## Reference analysis

The eleven JPEG screenshots in `docs/idea/references/` are the primary visual reference. They were inspected together on 2026-11-27. The repeated patterns are a true black canvas, charcoal cards without heavy outlines, compact information density, confident left-aligned white headings, bold numerical totals, pill selections, white/grey chart marks, sparse semantic category colour, and a floating capsule dock. Small actions occupy circular or rounded touch surfaces. The strongest analytics examples pair a large total with a compact bar chart, then category distributions and line/heatmap controls. The dock is visually separate from content and the capture action.

Adapt these principles to a professional journal. Do not copy finance content, branding, assistant character, logo, money layout, or decorative artwork.

## Latest accepted user requirements

- Premium black-first default: #000000 canvas, approximately #141414/#1D1D1D/#252525 card hierarchy, white emphasis, readable secondary text. Green/teal must not dominate.
- System/light/dark modes; Default, Dynamic, Catppuccin, Green Apple, Lavender, Midnight, Dusk, Nord, Tokyo Night and Monochrome palettes; independent OLED black option in dark mode. Android dynamic colours follow supported system APIs; other platforms fall back to Default.
- Shared typography, spacing, radii, cards, controls and charts, without new UI libraries or a framework change.
- Floating dock visually follows the reference capsule and icon-only pattern. This latest clarification supersedes the earlier requirement for visible labels. Retain full accessible destination names, selected semantics and comfortable targets. At large font sizes a full-name menu is acceptable for readable navigation.
- Preserve Home, Journal, Projects, Insights and Settings. Preserve quick capture, keyboard usability, safe areas and timer controls. The capture action must stay above the dock.
- Compact composer and daily summary, active-session presentation, recent work items, chronological journal groups, project identity, readable attachments and grouped settings.
- Interactive bars, line trend, heatmap and project/work-item/work-type breakdowns using authoritative time projections. Keep timer, manual exact, estimates and activity durations distinct. Unknown work is not zero work. Drill down to saved source records.
- Categories are existing custom work types: allow creating/renaming and assigning preset or custom hex colours; preserve prior assignments. Do not create a duplicate category taxonomy.
- Use sleek create/edit/delete icons for compact secondary actions. Every icon needs a descriptive accessibility name and >=48dp touch target. Destructive actions use semantic red plus confirmation; never rely on red alone. Keep primary capture/save controls legible and explicit.
- Shorter, clearer native Live Alert with concise title/state/elapsed presentation and reachable session actions. Android/OnePlus controls the actual promoted pill; verify physical presentation rather than claiming success from API flags.
- Subtle selection transitions and pressed states; no action delays or decorative motion loops. Respect platform animation settings.
- Preserve all functionality, offline behaviour, saved data/model/files, history and schema ownership. No reset/uninstall to make screenshots cleaner.

## Delivery evidence

This document records intent and inspected references, not proof of a finished redesign. See `UX_IMPLEMENTATION.md` for implementation and verification state, and `UI_UX_AUDIT.md` for the original complete audit. Host tests, Android device interaction checks, screenshots, keyboard/scroll/large-text checks and data-preservation checks are required before release claims. Dynamic wallpaper colours require runtime checks in addition to static palette contrast checks.
