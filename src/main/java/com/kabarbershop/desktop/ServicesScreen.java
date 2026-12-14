package com.kabarbershop.desktop;

import com.kabarbershop.model.Barber;
import com.kabarbershop.model.BarberService;
import com.kabarbershop.model.Service;
import java.awt.BorderLayout;
import java.awt.Font;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.swing.JLabel;

import static com.kabarbershop.desktop.DataTable.*;

final class ServicesScreen extends Screen {
    private record PriceRow(String barber, BarberService offering) {}
    private record Catalog(List<Service> services, Map<Integer, Barber> barbers) {}

    private final JLabel selection = Theme.label("Barber pricing", 16, Font.BOLD, Theme.CHARCOAL);
    private final DataTable<Service> services = new DataTable<>("Service catalog",
            col("Service", 218, Service::name), num("Minutes", 71, Service::durationMinutes));
    private final DataTable<PriceRow> prices = new DataTable<>("Barber-specific pricing",
            col("Barber", 180, PriceRow::barber), money("Price", 111, row -> row.offering.price()),
            num("Commission rate (%)", 141, row -> row.offering.commissionRate().doubleValue()));
    private final javax.swing.JTextField search = Controls.input("Search services", 15);
    private Map<Integer, Barber> barbers = Map.of();
    private long detailRequest;

    ServicesScreen(DesktopWindow window) {
        super(window);
        addControls(Controls.rows(Controls.toolbar(
                Theme.button("Add service", null, true, () -> CatalogDialogs.service(window, null)),
                FormActions.selection("Edit service", services, row -> true, row -> CatalogDialogs.service(window, row)),
                FormActions.selection("Delete service", services, row -> true, row ->
                        EditDialog.confirm(window, "Delete service", "Delete " + row.name()
                                + "? This also removes unreferenced barber assignments.", "Delete service",
                                () -> data.catalog.deleteService(row.id()))),
                Controls.search("Search", search)),
                Controls.toolbar(
                        FormActions.selection("Assign to barber", services, row -> true, row -> CatalogDialogs.assign(window, null, row)),
                        FormActions.selection("Edit pricing", prices, row -> true, row -> CatalogDialogs.pricing(window, row.offering)),
                        FormActions.selection("Remove assignment", prices, row -> true, row -> CatalogDialogs.remove(window, row.offering)))));
        Controls.onText(search, this::filter);
        services.setEmptyMessage("No services on record.");
        services.onSelection(this::showPrices);
        var right = Theme.clear(new BorderLayout(0, 7));
        right.add(selection, BorderLayout.NORTH);
        right.add(prices, BorderLayout.CENTER);
        body.add(Controls.split(Controls.section("Service catalog", services), right, 0.39, 16), BorderLayout.CENTER);
    }

    private void showPrices(Service selected) {
        long current = ++detailRequest;
        prices.setRows(List.of());
        if (selected == null) {
            selection.setText("Barber pricing");
            prices.setEmptyMessage("Select a service to view barber-specific pricing.");
            return;
        }
        selection.setText("Barber pricing · " + selected.name());
        prices.setEmptyMessage("Loading barber pricing…");
        Map<Integer, Barber> currentBarbers = barbers;
        detail(() -> data.offerings.byService(selected.id()).stream()
                .map(offering -> new PriceRow(barberName(currentBarbers.get(offering.barberId())), offering)).toList(), rows -> {
            if (current == detailRequest) {
                prices.setEmptyMessage("No barbers offer this service.");
                prices.setRows(rows);
            }
        }, message -> {
            if (current == detailRequest) {
                prices.setEmptyMessage(message);
            }
        });
    }

    private static String barberName(Barber barber) {
        return barber == null ? "Unavailable" : ShopData.barberName(barber);
    }

    private void filter() {
        String value = search.getText().strip().toLowerCase(java.util.Locale.ENGLISH);
        services.filter(service -> service.name().toLowerCase(java.util.Locale.ENGLISH).contains(value));
        if (services.selected() == null) {
            services.selectFirst();
        }
    }

    @Override void refresh() {
        var selected = services.selected();
        load(() -> new Catalog(data.services.list(), data.barbers.list().stream()
                .collect(Collectors.toMap(Barber::id, Function.identity()))), result -> {
            services.setRows(result.services);
            barbers = result.barbers;
            showPrices(null);
            if (selected != null) {
                services.selectMatching(row -> row.id() == selected.id());
            }
            filter();
        });
    }
}
