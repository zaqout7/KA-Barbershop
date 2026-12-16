package com.kabarbershop.desktop;

import com.kabarbershop.database.ReportingDao.ScheduleEntry;
import com.kabarbershop.model.AppointmentStatus;
import com.kabarbershop.model.DateRange;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JTextField;

import static com.kabarbershop.desktop.DataTable.*;
import static com.kabarbershop.desktop.RecordDialog.Field;

final class AppointmentsScreen extends Screen {
    private record StatusChoice(AppointmentStatus value) {
        @Override public String toString() {
            return value == null ? "All statuses" : Format.status(value);
        }
    }

    private final JTextField search = Controls.input("Search appointments", 18);
    private final JComboBox<StatusChoice> status;
    private final Controls.Range dates;
    private final DataTable<ScheduleEntry> table = new DataTable<>("Appointments table",
            time("Starts", 150, ScheduleEntry::start),
            col("Customer", 126, ScheduleEntry::customer), col("Barber", 119, ScheduleEntry::barber),
            col("Service", 158, ScheduleEntry::service), col("Status", 105, row -> row.appointment().status()),
            col("Channel", 75, row -> Format.channel(row.appointment().channel())),
            money("Price", 88, row -> row.appointment().price()),
            money("Commission", 100, row -> row.appointment().commissionAmount()));
    private final JButton details;
    private final AppointmentCalendar calendar;
    private final javax.swing.JPanel listControls;
    private boolean calendarSelected;

    AppointmentsScreen(DesktopWindow window) {
        super(window);
        dates = new Controls.Range(() -> window.shopNow().toLocalDate());
        List<StatusChoice> choices = new ArrayList<>();
        choices.add(new StatusChoice(null));
        for (AppointmentStatus value : AppointmentStatus.values()) {
            choices.add(new StatusChoice(value));
        }
        status = new JComboBox<>(choices.toArray(StatusChoice[]::new));
        Theme.combo(status);
        status.setName("Appointment status");
        status.getAccessibleContext().setAccessibleName("Appointment status");
        details = Theme.button("View details", null, false, () -> {
            ScheduleEntry selection = table.selected();
            if (selection != null) {
                showDetails(window, selection);
            }
        });
        details.setEnabled(false);
        table.onSelection(row -> details.setEnabled(row != null));
        table.onOpen(row -> showDetails(window, row));
        table.setEmptyMessage("No appointments match the current filters.");
        Controls.onText(search, this::filter);
        status.addActionListener(event -> filter());
        var filters = Theme.clear(new GridLayout(0, 1, 0, 6));
        filters.add(Controls.toolbar(Theme.button("New appointment", null, true, () -> new BookingDialog(window).open()),
                FormActions.selection("Reschedule", table, AppointmentsScreen::upcoming, row -> BookingDialog.reschedule(window, row)),
                FormActions.selection("Complete", table, AppointmentsScreen::upcoming, row -> confirmStatus(window, row, AppointmentStatus.COMPLETED, "Complete")),
                FormActions.selection("Cancel appointment", table, AppointmentsScreen::upcoming, row -> confirmStatus(window, row, AppointmentStatus.CANCELED, "Cancel appointment")),
                FormActions.selection("Mark not attended", table, AppointmentsScreen::upcoming, row ->
                        confirmStatus(window, row, AppointmentStatus.NOT_ATTENDED, "Mark not attended"))));
        filters.add(Controls.toolbar(Controls.search("Search", search), Controls.field("Status", status), details));
        filters.add(dates.toolbar(this::error, this::refresh));
        listControls = filters;
        calendar = new AppointmentCalendar(this);
        showView(true);
    }

    private void showView(boolean showCalendar) {
        calendarSelected = showCalendar;
        error("");
        var choices = Theme.clear(new BorderLayout(0, 6));
        var modes = Controls.toolbar(Theme.button("List", null, !showCalendar, () -> switchView(false)),
                Theme.button("Calendar", null, showCalendar, () -> switchView(true)));
        if (showCalendar) {
            modes.add(Theme.button("New appointment", null, true, () -> new BookingDialog(window).open()));
        } else {
            choices.add(listControls, BorderLayout.CENTER);
        }
        choices.add(modes, BorderLayout.NORTH);
        addControls(choices);
        body.remove(showCalendar ? table : calendar);
        body.add(showCalendar ? calendar : table, BorderLayout.CENTER);
        body.revalidate();
        body.repaint();
    }

    private void switchView(boolean showCalendar) {
        if (calendarSelected == showCalendar) return;
        if (!showCalendar) calendar.cancelPendingAction();
        showView(showCalendar);
        refresh();
    }

    private static boolean upcoming(ScheduleEntry row) {
        return row.appointment().status() == AppointmentStatus.UPCOMING;
    }

    private static void confirmStatus(DesktopWindow window, ScheduleEntry row, AppointmentStatus newStatus, String action) {
        EditDialog.confirm(window, action, action + " for " + row.customer() + " on "
                + Format.DATE_TIME.format(row.start()) + "? This finalizes the appointment status.", action,
                () -> window.data.scheduler.changeStatus(row.appointment(), newStatus));
    }

    private void filter() {
        String text = search.getText().strip().toLowerCase(Locale.ENGLISH);
        AppointmentStatus selected = ((StatusChoice) status.getSelectedItem()).value;
        table.filter(row -> (selected == null || selected == row.appointment().status())
                && (row.customer() + " " + row.barber() + " " + row.service() + " #" + row.appointment().id())
                .toLowerCase(Locale.ENGLISH).contains(text));
    }

    @Override
    void refresh() {
        if (calendarSelected) {
            calendar.refresh();
            return;
        }
        DateRange range = dates.active();
        load(() -> ShopData.latest(data.reports.schedule(range)), rows -> {
            table.setRows(rows);
            details.setEnabled(false);
            filter();
        });
    }

    static void showDetails(DesktopWindow window, ScheduleEntry row) {
        var a = row.appointment();
        List<RecordDialog.Action> actions = upcoming(row) ? List.of(
                new RecordDialog.Action("Reschedule", () -> BookingDialog.reschedule(window, row)),
                new RecordDialog.Action("Complete", () -> confirmStatus(window, row, AppointmentStatus.COMPLETED, "Complete")),
                new RecordDialog.Action("Cancel appointment", () -> confirmStatus(window, row, AppointmentStatus.CANCELED, "Cancel appointment")),
                new RecordDialog.Action("Mark not attended", () -> confirmStatus(window, row, AppointmentStatus.NOT_ATTENDED, "Mark not attended"))) : List.of();
        RecordDialog.show(window, "Appointment #" + a.id(), List.of(
                new Field("Customer", row.customer()), new Field("Barber", row.barber()),
                new Field("Service", row.service()), new Field("Date", Format.DATE.format(row.start())),
                new Field("Time window", Format.timeWindow(row.start(), row.end())),
                new Field("Status", Format.status(a.status())), new Field("Booking channel", Format.channel(a.channel())),
                new Field("Price", Format.money(a.price())), new Field("Commission", Format.money(a.commissionAmount()))), null, actions);
    }
}
