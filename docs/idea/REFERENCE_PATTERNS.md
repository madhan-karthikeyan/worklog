# UI/UX reference patterns

These six user-provided generated screens are retained as visual references, not implementation specifications. Borrow their information hierarchy and interaction ideas; do not reproduce their branding, wording, exact colors, or layouts. Worklog's session-first workflow remains authoritative.

## Saved reference images

1. **Journal** — [open image](./references/generated-layouts-2026-11/01-journal.png)

   ![Dark journal with period controls, date navigation, project filters and grouped entries](./references/generated-layouts-2026-11/01-journal.png)

2. **Project overview** — [open image](./references/generated-layouts-2026-11/02-project-overview.png)

   ![Project overview with a summary card, work items and timeline](./references/generated-layouts-2026-11/02-project-overview.png)

3. **Insights summary** — [open image](./references/generated-layouts-2026-11/03-insights-summary.png)

   ![Insights period selector, summary metrics and daily hours chart](./references/generated-layouts-2026-11/03-insights-summary.png)

4. **Insights breakdown** — [open image](./references/generated-layouts-2026-11/04-insights-breakdown.png)

   ![Project time cards, work-type breakdown and consistency heatmap](./references/generated-layouts-2026-11/04-insights-breakdown.png)

5. **Settings: workspace** — [open image](./references/generated-layouts-2026-11/05-settings-workspace.png)

   ![Settings grouped into workspace and notification sections](./references/generated-layouts-2026-11/05-settings-workspace.png)

6. **Settings: storage and privacy** — [open image](./references/generated-layouts-2026-11/06-settings-storage.png)

   ![Settings storage, backup, privacy and local-workspace rows](./references/generated-layouts-2026-11/06-settings-storage.png)

## Patterns worth adapting

### Journal: date first, filters easy to scan

- Keep the selected period and date prominent, with previous/next navigation beside it. A compact total for the visible period helps orient the user.
- Retain Worklog's **Day, Week and Calendar** period choices. The reference's **List** option is intentionally not adopted.
- Use a horizontally scrollable row for the most common scope filters, with a clear selected state and an “All” reset.
- Make tags a first-class Journal filter, not just text buried in search:
  - Provide a labelled **Tags** filter that opens a compact, searchable picker with colored tag chips.
  - Show active tags as removable chips near the results, plus a clear-all action and result count.
  - Allow search, date, project and tag filters to combine; keep the combination visible so the user understands why results are narrowed.
  - A session matches when one of its linked notes matches the selected tag. Keep the session as one timeline result and show the matching note/tag inside its expanded content; never duplicate the session once per matching note.
- Group entries by date. Cards can lead with a work-type icon/accent, title and short preview, then show project, tags, time, duration and attachment count as compact metadata.
- Preserve clear empty states, especially for a tag/date combination with no matches.

### Project overview: one useful summary, then work

- Give the project a recognizable icon and color, title and short description; keep edit/archive actions in a predictable overflow menu.
- A restrained summary card can show recorded time and a small number of verified counts. Avoid invented or ambiguous “focus” scores.
- Put current work items/statuses before the project timeline, with a direct route to manage them.
- Reuse the Journal's session timeline rather than creating a second, differently organized history. Project-specific notes remain nested in their session.

### Insights: answer questions in a stable order

- Put period controls first, followed by one clear total and only trustworthy comparisons.
- The daily chart should label its scale (including the Y-axis), each day, and the selected value. A highlighted bar and brief annotation can add emphasis without relying on color alone.
- Follow the trend with “where time went” project cards, then work-type mix, then longer-range consistency. Give every chart a legend, units and an accessible text description.
- Let period controls and horizontal gestures browse older ranges without changing the meaning of the chart. Animate value changes subtly and respect reduced-motion settings.

### Settings: grouped rows with plain-language outcomes

- Organize settings by purpose (workspace, notifications, storage/privacy), not as one long mixed list.
- Each row should have one recognizable icon, a short label, a useful current-state summary, and one obvious affordance: toggle for an immediate on/off setting, chevron for a detail page.
- Keep destructive actions, such as deleting local data, visually distinct and confirmed. Explain local storage, model use, and backup behavior before asking the user to act.
- Preserve the app's existing defaults: OLED/theme should apply before the first frame, and automatic AI organization stays opt-in.

## Worklog-specific guardrails

- The session is the primary work record. Quick Capture appears only during a session; captured notes and files belong inside that session in Journal.
- The timer uses project and work type as its context. These references' task-list patterns do not justify adding a work-item selector to the timer.
- Color should reinforce meaning (project, work type, tag, status, destructive action), while text and accessible labels remain understandable without color.
- Keep the dark/OLED treatment calm: dark surfaces, subtle borders, selective accent color and restrained blur. Do not copy the exact palette or card shapes.
- Prioritize one-hand reach, readable contrast, 48dp-class touch targets, scalable text, and scroll-safe layouts on the OnePlus 11R.

## Suggested Journal tag-filter behavior

Use the Journal's date navigation and project scope as the permanent context, then expose **Tags** as a visible filter action. Selecting tags should immediately narrow the session timeline, show the selected chips and count, and leave the filters easy to remove. Searching should include linked note text and tags. If multiple tags are selected, make the matching rule explicit; a simple “any selected tag” default is easier to understand than a hidden advanced query mode.

These are design recommendations for future refinements, not a claim that every pattern is already implemented.
