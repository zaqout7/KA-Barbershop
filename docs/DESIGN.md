# Desktop design

KA-Barbershop should feel like compact business software an operator can use throughout a shift. Use a charcoal sidebar for workspace identity and later navigation. Put working content on warm ivory, with white surfaces for tables and forms. Use flat surfaces and restrained borders, and reserve olive for selected navigation, primary actions, or important values.

| Role | Color |
| --- | --- |
| Sidebar and strong text | `#222923` |
| Accent and primary emphasis | `#405841` |
| Workspace background | `#F6F5F1` |
| Content surface | `#FFFFFF` |
| Subtle border | `#DDDFD8` |
| Secondary text | `#535B52` |

Use Segoe UI, then Carlito, Liberation Sans, and Java's logical `SansSerif`. Body text is typically 13–14 px, with short pane headings around 20–24 px. Use a small set of spacing steps such as 4, 8, 12, 16, 24, and 28 px. Keep margins consistent across screens and allow standard Swing layout managers to respond to platform font metrics and window resizing.

Use `JTable` and `JScrollPane` for dense datasets. Start with roughly 26–28 px rows at normal scale, readable headers, right-aligned currency, clear selection, and visible keyboard focus. Use aligned labels next to input fields, logical tab order, and specific validation feedback. Pair color cues with text. Use standard Swing accessibility and input maps for interactive controls.

Keep navigation tied to real workflows. Use rectangular surfaces and low visual ornament. Omit gradients, glass effects, oversized headings, pill-heavy layouts, and decorative cards.

UI/UX Pro Max supplies general guidance on hierarchy and accessibility. The project palette, typography, and `swing-ui-design` skill govern the native implementation.

## Phase 3 workspace

The fixed sidebar identifies K&A Barbershop and keeps all eight views and the database connection action in one place. Graphics2D line icons accompany visible text. The olive selection and focus outlines serve distinct navigation purposes. `Alt+1` through `Alt+8` navigate the views in sidebar order, `F5` refreshes, and `Ctrl+,` opens database settings.

Use a full-width table for bookings or availability and a directory-and-detail layout for customers, barbers, and services. Numeric cells and headers align to the right. Status and availability text remain readable without color. Row selection drives the linked history or detail, and appointment and review tables open details with Enter or a double-click. Blank date fields represent all time until a range is applied. Date entry uses `YYYY-MM-DD`, with an inclusive Through date.

The Overview defaults to today's date in `Asia/Hebron`. Its daily schedule, counts, revenue, commissions, and workload follow the selected date. Recent appointments cover all dates. Financial reports use completed appointments for revenue, commissions, and net shop revenue, and show statuses separately. [Screenshot index](https://github.com/zaqout7/KA-Barbershop/blob/v1.0.5/docs/screenshots/phase-3/README.md)

## Phase 4 management controls

Use olive for the entry action on each screen and white buttons for actions that require a selected row. A confirmation dialog identifies the record before deletion or a terminal appointment action. Forms keep entered values on validation or database errors and disable repeat submission until the write returns. Booking shows the price and commission alongside the selected customer, barber, service, slot, and channel before the operator confirms. If the slot or price changed, the operator can refresh the choices and review the current values. [Management screenshots](https://github.com/zaqout7/KA-Barbershop/blob/v1.0.5/docs/screenshots/phase-4/README.md)

## Phase 5 desktop refinements

The new booking dialog starts with current and future compatible slots in Asia/Hebron. Turn on **Include historical slots** to choose a past window for academic demonstrations. The Overview labels the date used by its daily figures. Date filters accept an inclusive Through date and return to all time when both fields are blank. Tables keep visible keyboard selection and add a subtle mouse hover. The footer confirms a save after the PostgreSQL transaction completes.

## Calendar and availability

Appointments has **List** and **Calendar** modes. Calendar follows the approved week strip and barber grid in the existing English left-to-right workspace. The selected date determines the day query in Asia/Hebron shop time. Barber columns and the time axis stay aligned during scrolling. Interval height follows the stored duration. Green marks available time, blue marks appointments, and light red marks gaps. Tab and the arrow keys move focus between intervals. Space opens the focused action.

Availability uses editable Swing date and time fields with pickers. Preset or custom durations set the end field automatically. Manually edited end values allow cross-midnight windows. Batch mode shows a live slot and unused-time summary before saving. The same working hours can apply to selected weekdays across a date range.
