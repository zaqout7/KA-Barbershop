package com.kabarbershop.desktop;

import com.kabarbershop.model.Barber;
import com.kabarbershop.model.BarberService;
import com.kabarbershop.model.Customer;
import com.kabarbershop.model.Service;
import java.util.List;

final class CatalogDialogs {
    private CatalogDialogs() {}

    static void customer(DesktopWindow window, Customer current) {
        var initial = current == null ? new FormActions.Contact("", "", "")
                : new FormActions.Contact(current.firstName(), current.lastName(), current.phoneNumber());
        FormActions.contact(window, current == null ? "Add customer" : "Edit customer", initial, form -> {
            if (current == null) {
                window.data.catalog.createCustomer(form.firstName(), form.lastName(), form.phone());
            } else {
                window.data.catalog.updateCustomer(current.id(), form.firstName(), form.lastName(), form.phone());
            }
        });
    }

    static void barber(DesktopWindow window, Barber current) {
        if (current != null) {
            var initial = new FormActions.Contact(current.firstName(), current.lastName(), current.phoneNumber());
            FormActions.contact(window, "Edit barber", initial, form ->
                    window.data.catalog.updateBarber(current.id(), form.firstName(), form.lastName(), form.phone()));
            return;
        }
        var dialog = new EditDialog(window, "Add barber", "Save");
        var first = dialog.text("First name", "");
        var last = dialog.text("Last name", "");
        var phone = dialog.text("Phone number", "");
        var generate = new javax.swing.JCheckBox("Generate 30 days of working hours", WorkingHoursPreferences.load().automatic());
        generate.setOpaque(false);
        dialog.field("Work schedule", generate);
        dialog.hint("Default hours vary by day. Fridays stay closed. Edit schedules in Availability.");
        dialog.open(() -> {
            var given = FormActions.required(first.getText(), "First name");
            var family = FormActions.required(last.getText(), "Last name");
            var number = FormActions.required(phone.getText(), "Phone number");
            var schedule = generate.isSelected() ? window.shopNow().toLocalDate() : null;
            return () -> window.data.catalog.createBarber(given, family, number, schedule);
        });
    }

    static void service(DesktopWindow window, Service current) {
        var dialog = new EditDialog(window, current == null ? "Add service" : "Edit service", "Save");
        var name = dialog.text("Service name", current == null ? "" : current.name());
        var minutes = dialog.text("Duration (minutes)", current == null ? "" : Integer.toString(current.durationMinutes()));
        dialog.open(() -> {
            String label = FormActions.required(name.getText(), "Service name");
            int duration = FormActions.integer(minutes.getText(), "Duration");
            return () -> {
                if (current == null) {
                    window.data.catalog.createService(label, duration);
                } else {
                    window.data.catalog.updateService(current.id(), label, duration);
                }
            };
        });
    }

    static void assign(DesktopWindow window, Barber barber, Service service) {
        var dialog = new EditDialog(window, "Assign service", "Assign");
        var barbers = new SearchableChoice<>(dialog, "Barber", ShopData::barberName, "Choose a barber");
        var services = new SearchableChoice<>(dialog, "Service", Service::name, "Choose a service");
        if (barber != null) barbers.rows(List.of(barber), "Choose a barber", barber);
        if (service != null) services.rows(List.of(service), "Choose a service", service);
        barbers.enabled(barber == null);
        services.enabled(service == null);
        var amount = dialog.text("Price (ILS)", "");
        var rate = dialog.text("Commission rate (%)", "");
        dialog.hint("Set the price and commission for this barber and service.");
        if (barber == null) {
            dialog.fetch(window.data.barbers::list, rows ->
                    barbers.rows(rows, "Choose a barber", null));
        }
        if (service == null) {
            dialog.fetch(window.data.services::list, rows ->
                    services.rows(rows, "Choose a service", null));
        }
        dialog.open(() -> {
            Barber chosenBarber = EditDialog.require(barbers.selected(), "Choose a barber.");
            Service chosenService = EditDialog.require(services.selected(), "Choose a service.");
            var price = FormActions.decimal(amount.getText(), "Price");
            var commission = FormActions.decimal(rate.getText(), "Commission rate");
            return () -> window.data.catalog.createOffering(chosenBarber, chosenService, price, commission);
        });
    }

    static void pricing(DesktopWindow window, BarberService offering) {
        var dialog = new EditDialog(window, "Edit pricing", "Save");
        var amount = dialog.text("Price (ILS)", offering.price().toPlainString());
        var rate = dialog.text("Commission rate (%)", offering.commissionRate().toPlainString());
        dialog.hint("The new price and commission apply to future bookings.");
        dialog.open(() -> {
            var price = FormActions.decimal(amount.getText(), "Price");
            var commission = FormActions.decimal(rate.getText(), "Commission rate");
            return () -> window.data.catalog.updateOfferingPricing(offering.id(), price, commission);
        });
    }

    static void remove(DesktopWindow window, BarberService offering) {
        EditDialog.confirm(window, "Remove assignment",
                "Remove this service from the barber? PostgreSQL protects assignments with appointment history.",
                "Remove assignment", () -> window.data.catalog.deleteOffering(offering.id()));
    }
}
