# RecruitAI Design System

This document defines the visual and interaction foundations for the React + TypeScript application. It is intentionally screen-agnostic. The product should feel trustworthy, clear, efficient, and calm, with AI-assisted results presented as explainable evidence rather than magic.

## 1. Principles

- **Clear over clever:** use familiar patterns and plain language.
- **Evidence first:** pair match scores and AI output with explanations, status, and provenance.
- **Role-neutral foundations:** candidate, recruiter, company admin, and platform admin experiences share the same components.
- **Accessible by default:** target WCAG 2.1 AA; never rely on color alone.
- **Progressive disclosure:** keep primary actions visible and reveal complex details when needed.
- **Safe actions:** distinguish destructive actions, confirm irreversible changes, and preserve user input after errors.

## 2. Design Tokens

Use semantic CSS custom properties as the public styling API. Components must reference semantic tokens rather than raw color values. The initial release uses a light theme; token naming must permit a future dark theme without component rewrites.

### 2.1 Colors

#### Core palette

| Token | Value | Purpose |
|---|---:|---|
| `--color-brand-50` | `#EEF2FF` | Subtle brand background |
| `--color-brand-100` | `#E0E7FF` | Selected/hover background |
| `--color-brand-600` | `#4F46E5` | Primary actions, active navigation |
| `--color-brand-700` | `#4338CA` | Primary hover |
| `--color-brand-800` | `#3730A3` | Primary pressed |
| `--color-neutral-0` | `#FFFFFF` | Elevated surfaces |
| `--color-neutral-50` | `#F8FAFC` | App background |
| `--color-neutral-100` | `#F1F5F9` | Subtle fills |
| `--color-neutral-200` | `#E2E8F0` | Borders and dividers |
| `--color-neutral-400` | `#94A3B8` | Disabled content |
| `--color-neutral-500` | `#64748B` | Secondary text |
| `--color-neutral-700` | `#334155` | Body text |
| `--color-neutral-900` | `#0F172A` | Headings and primary text |
| `--color-success-50` | `#ECFDF5` | Success background |
| `--color-success-700` | `#047857` | Success text/icon |
| `--color-warning-50` | `#FFFBEB` | Warning background |
| `--color-warning-700` | `#B45309` | Warning text/icon |
| `--color-danger-50` | `#FEF2F2` | Error/destructive background |
| `--color-danger-700` | `#B91C1C` | Error/destructive text |
| `--color-info-50` | `#EFF6FF` | Informational background |
| `--color-info-700` | `#1D4ED8` | Informational text/icon |

#### Semantic aliases

```css
:root {
  --color-bg: var(--color-neutral-50);
  --color-surface: var(--color-neutral-0);
  --color-surface-subtle: var(--color-neutral-100);
  --color-text: var(--color-neutral-900);
  --color-text-secondary: var(--color-neutral-500);
  --color-border: var(--color-neutral-200);
  --color-action: var(--color-brand-600);
  --color-focus: #2563eb;
}
```

- Body text and interactive controls must meet 4.5:1 contrast; large text and meaningful graphical objects must meet 3:1.
- Status badges include text and, where useful, an icon—not color alone.
- Match quality colors are supporting cues only. Always display the numeric score and a text explanation. Suggested ranges: high `80–100` uses success, moderate `50–79` uses warning, low `0–49` uses neutral rather than danger. A low match is not an error.

### 2.2 Typography

Use `Inter`, falling back to `system-ui, -apple-system, "Segoe UI", sans-serif`. Use tabular numerals for scores, counts, dates in tables, and metrics.

| Style | Size / line height | Weight | Use |
|---|---|---:|---|
| Display | `36px / 44px` | 700 | Rare product-level emphasis |
| Heading 1 | `30px / 38px` | 700 | Page title |
| Heading 2 | `24px / 32px` | 700 | Major section |
| Heading 3 | `20px / 28px` | 600 | Card or subsection title |
| Heading 4 | `16px / 24px` | 600 | Compact group title |
| Body large | `18px / 28px` | 400 | Introductory text |
| Body | `16px / 24px` | 400 | Default copy and controls |
| Body small | `14px / 20px` | 400 | Metadata and table content |
| Label | `14px / 20px` | 600 | Form and UI labels |
| Caption | `12px / 16px` | 500 | Timestamps and tertiary metadata |

- Keep prose lines near 60–75 characters.
- Do not use font sizes below 12px.
- Use sentence case for headings, labels, buttons, and table headers.

### 2.3 Spacing, shape, and elevation

Use a 4px base unit: `0, 4, 8, 12, 16, 24, 32, 40, 48, 64, 80`.

- Inline icon gap: `8px`.
- Compact control grouping: `8–12px`.
- Form field gap: `16px`; section gap: `24–32px`.
- Card padding: `16px` compact, `24px` default, `32px` spacious.
- Border radius: `6px` small, `8px` controls, `12px` cards/dialogs, full radius for pills.
- Default border: `1px solid var(--color-border)`.
- Prefer borders and surface contrast. Reserve subtle shadow for menus, dialogs, and floating elements: `0 8px 24px rgb(15 23 42 / 0.12)`.

## 3. Grid and Layout

- Use a responsive 12-column grid on desktop, 8 columns on tablet, and 4 columns on mobile.
- Maximum content width: `1280px`; centered with `24px` desktop gutters, `20px` tablet gutters, and `16px` mobile gutters.
- Default column gap: `24px` desktop, `20px` tablet, `16px` mobile.
- Use a narrower `720px` maximum for long-form reading and complex single-column forms.
- Dense data areas may use the full content width. Do not reduce readable content merely to keep decorative whitespace.
- Establish hierarchy with spacing and typography before adding containers.
- Layering scale: base `0`, sticky `10`, dropdown `100`, overlay `200`, modal `300`, toast `400`, tooltip `500`.

## 4. Buttons

### Variants

- **Primary:** one principal action per region; brand fill, white text.
- **Secondary:** supporting action; white surface, neutral border, dark text.
- **Tertiary/ghost:** low-emphasis actions; transparent until hover.
- **Destructive:** reserved for delete, disable, reject, or similarly harmful actions; danger treatment.
- **Link button:** navigation-like action inside prose; underlined on hover and focus.

### Sizing and behavior

- Small: `32px`; default: `40px`; large: `48px`. Maintain at least a `44 × 44px` touch target through padding or hit area.
- Use verb-led labels such as “Upload CV” or “Publish job.” Avoid ambiguous labels such as “OK.”
- Loading buttons retain their width, show a spinner, and use a progress label when helpful. Disable duplicate submission without making the control disappear.
- Disabled buttons are not a substitute for explaining unmet requirements. Provide adjacent guidance.
- Icon-only buttons require an accessible name and tooltip. Destructive icons must not rely on the trash symbol alone when ambiguity is possible.
- Focus uses a visible `2px` focus ring with `2px` offset; do not remove browser focus without a replacement.

## 5. Forms

- Place persistent labels above controls. Placeholder text is an example, never the only label.
- Default control height is `40px`; use `48px` for prominent authentication or upload actions.
- Keep related fields together using `fieldset` and `legend` where appropriate.
- Indicate required fields in text or with an asterisk whose meaning is stated once. Optional fields may be marked “Optional.”
- Help text appears below the label or control. Validation messages appear beneath the affected control and are programmatically associated with it.
- Validate on blur or submission; avoid disruptive validation on every keystroke. On failed submission, preserve values, show a summary, and focus the first invalid field.
- Error state uses danger border, icon, and message. Success styling should be used only when confirmation adds value.
- Textareas resize vertically. Show character limits before users reach them.
- Selects, comboboxes, date pickers, tag inputs, and file uploads must support keyboard operation and clear selected-value removal.
- File upload must communicate accepted formats, maximum size, upload progress, processing status, and recovery actions.
- Use checkboxes for independent choices, radios for one choice from a visible set, and switches only for settings that take effect immediately.
- Destructive or privacy-sensitive changes require confirmation with consequences stated plainly.

## 6. Cards

- Use cards for a single coherent object or summary, not as a wrapper for every section.
- Default card: surface background, `1px` border, `12px` radius, `24px` padding.
- Structure consistently: optional eyebrow/status, title, supporting metadata, body, then actions.
- Entire-card links must retain visible focus and must not contain conflicting nested actions. Otherwise, link the title and keep actions separate.
- Selected cards use a brand border plus a non-color cue such as a checkmark or “Selected” label.
- Match cards must show score, basis/explanation access, and freshness where relevant. Do not present AI-generated content as verified user data.

## 7. Tables and Dense Data

- Use tables for comparable structured records. Use cards or lists when items have dissimilar content.
- Headers are left-aligned except numeric columns, which are right-aligned and use tabular numerals.
- Row height: `48px` compact or `56px` default. Header height: at least `44px`.
- Provide a visible label/caption, sortable-header state, pagination status, and accessible names for row actions.
- Sticky headers are appropriate for long datasets. First columns may be sticky only when horizontal scrolling is unavoidable.
- Never communicate state through row color alone. Use a labeled status badge.
- On narrow screens, preserve table semantics when horizontal comparison matters and provide horizontal scrolling with an affordance. Convert to stacked records only when comparison is secondary.
- Loading uses stable skeleton rows; empty states explain why no data appears and offer a relevant next action. Error states provide retry when safe.
- Bulk actions appear only after selection and state the selection count.

## 8. Navigation

- Use a consistent app shell with product identity, role-appropriate primary navigation, notifications, and account access.
- Active items use color plus a persistent marker or filled background and `aria-current="page"`.
- Desktop supports a sidebar for authenticated, multi-section workspaces. Mobile uses a compact header and an accessible navigation drawer; do not simply shrink the sidebar.
- Keep global navigation stable between roles while showing only authorized destinations. Frontend visibility is not authorization enforcement.
- Breadcrumbs are appropriate for hierarchy deeper than one level; the current page is plain text.
- Tabs switch peer views within the same context. They are not a substitute for primary navigation and must support arrow-key behavior.
- Menus close on Escape, return focus to their trigger, and never hide the only route to a critical action.

## 9. Feedback and Status

### System feedback

- **Inline message:** field-level or local guidance.
- **Banner/alert:** persistent page- or section-level information requiring awareness.
- **Toast:** brief confirmation for completed, non-critical actions; never the only presentation of an error users must resolve.
- **Dialog:** focused confirmation or short task. Avoid multi-step or information-heavy work inside modals.

All feedback uses an icon, concise title when needed, descriptive text, and an action when recovery is possible. Announce dynamic updates using an appropriate `aria-live` region without repeatedly interrupting assistive technology.

### Loading and asynchronous work

- Use skeletons for initial content loading, inline spinners for small actions, and determinate progress when a meaningful percentage is available.
- CV analysis and match recalculation are non-blocking. Show current state (`Pending`, `Processing`, `Completed`, `Failed`), what users can do meanwhile, and retry or help when failed.
- Preserve layout during loading to avoid cumulative shift.
- After optimistic updates, reconcile with the server and restore the prior state with a clear message if the request fails.

### Empty, success, warning, and error states

- Empty states distinguish first use, no search results, and filtered-out results.
- Success confirms the outcome and next available action; avoid celebratory treatment for routine operations.
- Warnings explain risk without blocking safe continuation.
- Errors use human-readable language, avoid stack traces, and never expose CV content, tokens, or provider details.
- Offline or provider-unavailable messaging must clarify which non-AI features remain usable.

### Domain statuses

Use consistent badges for job, company verification, CV analysis, application, interview response, and notification states. Labels must match backend terminology while the surrounding copy may use friendlier explanations. Reserve danger styling for failure, rejection, disabling, or destructive risk—not ordinary inactive states such as `DRAFT`, `CLOSED`, or `WITHDRAWN`.

## 10. Responsive Behavior

Use content-driven CSS with these reference breakpoints:

| Name | Width | Typical behavior |
|---|---:|---|
| Mobile | `< 640px` | 4 columns, 16px gutters, single-column forms |
| Tablet | `640–1023px` | 8 columns, 20px gutters, adaptive two-column regions |
| Desktop | `≥ 1024px` | 12 columns, 24px gutters, persistent workspace navigation |
| Wide | `≥ 1440px` | Keep content capped at 1280px; do not stretch prose |

- Design mobile layouts by reflowing priority, not by hiding essential functionality.
- Stack form fields and action groups on mobile; primary actions may become full width. Keep destructive actions visually separate.
- Touch targets are at least `44 × 44px`, with enough space to avoid accidental activation.
- Side panels become full-screen sheets or inline sections on small screens. Dialogs use nearly full viewport width with safe margins.
- Filters collapse into an accessible drawer or disclosure while active filters remain visible and removable.
- Charts and score breakdowns must have text alternatives and readable legends. Simplify visualization density before enabling horizontal scrolling.
- Support browser zoom to 200% without loss of content or function, long translated strings, and reduced-motion preferences.

## 11. Accessibility and Content Standards

- Use semantic HTML first; add ARIA only where native semantics are insufficient.
- Maintain a logical heading order and DOM order that matches the visual order.
- Every interactive element is reachable and operable by keyboard, with a visible focus state.
- Provide a skip link and move focus intentionally after route changes, dialogs, and validation failures.
- Icons are decorative when adjacent text supplies meaning; otherwise they require an accessible name.
- Respect `prefers-reduced-motion`. Keep functional transitions subtle, generally `120–200ms`, and avoid motion that blocks interaction.
- Use concise, translatable copy. Do not concatenate sentence fragments in code, and allow layout expansion for localization.
- Refer to automated analysis as “AI-assisted.” Clearly distinguish extracted suggestions from candidate-confirmed data and private recruiter notes from candidate-visible content.

## 12. React Implementation Guidance

- Build typed primitives and composed components; do not recreate styles within feature modules.
- Expose variants through TypeScript props and map them to semantic tokens.
- Components must include hover, active, focus-visible, disabled, loading, empty, and error behavior where applicable.
- Prefer controlled APIs for complex form components and integrate them consistently with React Hook Form and schema validation.
- Document reusable components in isolation, including responsive and accessibility states.
- Test behavior and accessible names rather than implementation details. Include keyboard interaction and feedback-state tests for critical primitives.

This foundation should be validated with real content and representative data before individual screens are designed. New tokens or patterns should be added only when an existing semantic option cannot express a verified product need.
