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
        var initial = current == null ? new FormActions.Contact("", "", "")
                : new FormActions.Contact(current.firstName(), current.lastName(), current.phoneNumber());
        FormActions.contact(window, current == null ? "Add barber" : "Edit barber", initial, form -> {
            if (current == null) {
                window.data.catalog.createBarber(form.firstName(), form.lastName(), form.phone());
            } else {
                window.data.catalog.updateBarber(current.id(), form.firstName(), form.lastName(), form.phone());
            }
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
        var barbers = dialog.choice("Barber", barber == null ? List.<Barber>of() : List.of(barber),
                ShopData::barberName, barber == null ? "Choose a barber" : null);
        var services = dialog.choice("Service", service == null ? List.<Service>of() : List.of(service),
                Service::name, service == null ? "Choose a service" : null);
        barbers.setEnabled(barber == null);
        services.setEnabled(service == null);
        var amount = dialog.text("Price (ILS)", "");
        var rate = dialog.text("Commission rate (%)", "");
        dialog.hint("Set the price and commission for this barber and service.");
        if (barber == null) {
            dialog.fetch(window.data.barbers::list, rows ->
                    EditDialog.choices(barbers, rows, ShopData::barberName, "Choose a barber"));
        }
        if (service == null) {
            dialog.fetch(window.data.services::list, rows ->
                    EditDialog.choices(services, rows, Service::name, "Choose a service"));
        }
        dialog.open(() -> {
            Barber chosenBarber = EditDialog.require(EditDialog.selected(barbers), "Choose a barber.");
            Service chosenService = EditDialog.require(EditDialog.selected(services), "Choose a service.");
            var price = FormActions.decimal(amount.getText(), "Price");
            var commission = FormActions.decimal(rate.getText(), "Commission rate");
            return () -> window.data.catalog.createOffering(chosenBarber.id(), chosenService.id(), price, commission);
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
