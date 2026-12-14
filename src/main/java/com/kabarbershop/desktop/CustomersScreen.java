package com.kabarbershop.desktop;

import com.kabarbershop.database.ReportingDao.ScheduleEntry;
import com.kabarbershop.model.Customer;
import com.kabarbershop.model.DateRange;
import java.awt.BorderLayout;
import java.awt.Font;
import java.util.List;
import java.util.Locale;
import javax.swing.JLabel;
import javax.swing.JTextField;

import static com.kabarbershop.desktop.DataTable.*;

final class CustomersScreen extends Screen {
    private final JTextField search = Controls.input("Search customers", 20);
    private final JLabel selection = Theme.label("Appointment history", 16, Font.BOLD, Theme.CHARCOAL);
    private final DataTable<Customer> directory = new DataTable<>("Customer records",
            col("Customer", 165, CustomersScreen::name), col("Phone", 105, Customer::phoneNumber));
    private final DataTable<ScheduleEntry> history = new DataTable<>("Customer appointment history",
            time("Starts", 137, ScheduleEntry::start), col("Service", 140, ScheduleEntry::service),
            col("Barber", 114, ScheduleEntry::barber), col("Status", 92, row -> row.appointment().status()),
            money("Price", 90, row -> row.appointment().price()));
    private long detailRequest;

    CustomersScreen(DesktopWindow window) {
        super(window);
        addControls(Controls.toolbar(
                Theme.button("Add customer", null, true, () -> CatalogDialogs.customer(window, null)),
                FormActions.selection("Edit customer", directory, row -> true, row -> CatalogDialogs.customer(window, row)),
                FormActions.selection("Delete customer", directory, row -> true, row ->
                        EditDialog.confirm(window, "Delete customer", "Delete " + name(row)
                                + "? Customers with appointment history are protected.", "Delete customer",
                                () -> data.catalog.deleteCustomer(row.id()))),
                Controls.search("Search", search)));
        directory.setEmptyMessage("No customers match the search.");
        history.setEmptyMessage("Select a customer to view their appointments.");
        directory.onSelection(this::showHistory);
        history.onOpen(row -> AppointmentsScreen.showDetails(window, row));
        Controls.onText(search, this::filter);
        var right = Theme.clear(new BorderLayout(0, 7));
        right.add(selection, BorderLayout.NORTH);
        right.add(history, BorderLayout.CENTER);
        body.add(Controls.split(Controls.section("Customer records", directory), right, 0.32, 16), BorderLayout.CENTER);
    }

    private void filter() {
        String value = search.getText().strip().toLowerCase(Locale.ENGLISH);
        directory.filter(row -> (name(row) + " " + row.phoneNumber()).toLowerCase(Locale.ENGLISH).contains(value));
        if (directory.selected() == null) {
            directory.selectFirst();
        }
    }

    private static String name(Customer customer) {
        return customer.firstName() + " " + customer.lastName();
    }

    private void showHistory(Customer customer) {
        long current = ++detailRequest;
        history.setRows(List.of());
        if (customer == null) {
            selection.setText("Appointment history");
            history.setEmptyMessage("Select a customer to view their appointments.");
            return;
        }
        selection.setText("Appointment history · " + name(customer));
        history.setEmptyMessage("Loading appointment history…");
        detail(() -> ShopData.latest(data.reports.customerHistory(customer.id(), DateRange.allTime())), rows -> {
            if (current == detailRequest) {
                history.setEmptyMessage("This customer has no appointments.");
                history.setRows(rows);
            }
        }, message -> {
            if (current == detailRequest) {
                history.setEmptyMessage(message);
            }
        });
    }

    @Override void refresh() {
        var selected = directory.selected();
        load(data.customers::list, rows -> {
            directory.setRows(rows);
            showHistory(null);
            if (selected != null) {
                directory.selectMatching(row -> row.id() == selected.id());
            }
            filter();
        });
    }
}
