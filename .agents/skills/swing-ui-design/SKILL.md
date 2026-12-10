---
name: swing-ui-design
description: Design, implement, or review native KA-Barbershop Swing and AWT windows, tables, forms, keyboard access, and typography.
---

# Swing UI design

- Start with [the project design](../../../docs/DESIGN.md). Use UI/UX Pro Max for general guidance on hierarchy, accessibility, and interaction. Implement with Swing and AWT using this skill and the project design as the authority.
- Apply the project palette and font fallback. Use layout managers, predictable spacing, compact rows, visible field labels, and clear focus. Favor standard Swing controls and meaningful commands.
- Build and mutate components on the event dispatch thread. Use `SwingWorker` for database work and return results to the event dispatch thread. Keep input errors close to the field and keep the user's edits on failure.
- Verify keyboard order, focus, selection, resizing, and legibility under Xvfb. Use the project's smoke check for the foundation window.
