package com.kabarbershop.database;

import com.kabarbershop.model.Availability;
import com.kabarbershop.model.BookingChannel;
import com.kabarbershop.model.DateRange;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.kabarbershop.model.AppointmentStatus.CANCELED;
import static com.kabarbershop.model.AppointmentStatus.COMPLETED;
import static com.kabarbershop.model.AppointmentStatus.NOT_ATTENDED;
import static com.kabarbershop.model.AppointmentStatus.UPCOMING;

public final class DatabaseIntegration {
    private static final LocalDateTime FIRST_SLOT = LocalDateTime.of(2027, 1, 5, 9, 0);
    private static final DateRange ALL = DateRange.allTime();

    private final Database database = new Database();
    private final CatalogService catalog = new CatalogService(database);
    private final SchedulingService scheduling = new SchedulingService(database);
    private final ReviewService reviews = new ReviewService(database);
    private final CustomerDao customerDao = new CustomerDao(database);
    private final BarberDao barberDao = new BarberDao(database);
    private final ServiceDao serviceDao = new ServiceDao(database);
    private final BarberServiceDao offeringDao = new BarberServiceDao(database);
    private final AvailabilityDao availabilityDao = new AvailabilityDao(database);
    private final AppointmentDao appointmentDao = new AppointmentDao(database);
    private final ReviewDao reviewDao = new ReviewDao(database);
    private final ReportingDao reports = new ReportingDao(database);

    public static void main(String[] args) throws Exception {
        var suite = new DatabaseIntegration();
        suite.connectionSettings();
        suite.seedAndReports();
        suite.crudAndRules();
        suite.rollback();
        suite.concurrentBookingAndIds();
        suite.disconnectionAndRecovery(args[0], args[1], args[2]);
        System.out.println("Phase 2 PostgreSQL integration passed (6 groups).");
    }

    private void connectionSettings() {
        database.verify();
        DatabaseSettings settings = DatabaseSettings.fromEnvironment();
        database.connectForSession(settings);
        String invalidPassword = UUID.randomUUID().toString();
        DatabaseException auth = databaseFailure(DatabaseException.Kind.AUTHENTICATION,
                () -> database.connectForSession(new DatabaseSettings(settings.url(), settings.username(), invalidPassword)));
        require(auth.getCause() == null && !auth.toString().contains(invalidPassword), "Redacted authentication error");
        require(!settings.toString().contains(settings.url()) && !settings.toString().contains(settings.password()),
                "Redacted settings");
        database.verify();
        database.clearSessionSettings();
        database.verify();
        databaseFailure(DatabaseException.Kind.CONFIGURATION, () -> new DatabaseSettings("wrong URL", null, null));
        System.out.println("PASS JDBC, environment settings, session override, failed sign-in, and redaction");
    }

    private void seedAndReports() {
        List<Integer> counts = List.of(customerDao.list().size(), barberDao.list().size(), serviceDao.list().size(),
                offeringDao.list().size(), availabilityDao.list().size(), appointmentDao.list().size(),
                reviewDao.list().size());
        equal(List.of(5, 5, 5, 6, 7, 8, 5), counts, "Seed row counts");
        equal(41, counts.stream().mapToInt(Integer::intValue).sum(), "Total seed rows");
        equal(Map.of(COMPLETED, 5L, UPCOMING, 1L, CANCELED, 1L, NOT_ATTENDED, 1L),
                reports.statusCounts(ALL), "Seed appointment counts");
        var totals = reports.revenueTotals(ALL);
        equal(5L, totals.completed(), "Realized appointments");
        money("113.00", totals.revenue(), "Realized revenue");
        money("49.20", totals.commission(), "Realized commission");
        money("63.80", totals.netRevenue(), "Net revenue");
        LocalDate day = LocalDate.of(2026, 12, 1);
        equal(7, reports.dailySchedule(day).size(), "Daily schedule");
        equal(1L, reports.statusCounts(DateRange.day(day.plusDays(1))).get(NOT_ATTENDED), "Range start included");
        equal(0L, reports.statusCounts(DateRange.day(day)).get(NOT_ATTENDED), "Range end excluded");
        money("0.00", reports.revenueTotals(DateRange.day(day.plusDays(1))).revenue(), "Non-completed excluded");
        equal(2, reports.customerHistory(1, ALL).size(), "Customer history");
        equal(1, appointmentDao.filter(2, 1, UPCOMING, DateRange.day(day)).size(), "Appointment filters");
        equal(4L, reports.barberWorkload(ALL).stream().filter(row -> row.barberId() == 1)
                .findFirst().orElseThrow().total(), "Barber workload");
        var breakdown = reports.revenueBreakdown(ALL);
        money("45.00", breakdown.stream().filter(row -> row.barberId() == null && Integer.valueOf(1).equals(row.serviceId()))
                .findFirst().orElseThrow().totals().revenue(), "Service subtotal");
        money("20.00", breakdown.stream().filter(row -> Integer.valueOf(1).equals(row.barberId())
                && row.serviceId() == null).findFirst().orElseThrow().totals().revenue(), "Barber subtotal");
        equal(5L, breakdown.stream().filter(row -> row.barberId() != null && row.serviceId() != null).count(),
                "Barber/service breakdowns");
        money("49.20", reports.commissionsByBarber(ALL).stream().map(ReportingDao.BarberCommission::commission)
                .reduce(BigDecimal.ZERO, BigDecimal::add), "Barber commissions");
        money("9.00", reports.averageBarberRatings(DateRange.day(day)).stream().filter(row -> row.barberId() == 1)
                .findFirst().orElseThrow().averageRating(), "Barber average rating");
        System.out.println("PASS 7 tables, 41 rows, 8 appointments, ILS 113.00 / 49.20 / 63.80, and reporting ranges");
    }

    private void crudAndRules() {
        var customer = catalog.createCustomer("Test_%", "Customer", "010100001");
        int customerId = customer.id();
        equal(customer, customerDao.find(customerId).orElseThrow(), "Customer read");
        equal(List.of(customer), customerDao.search("_%"), "Customer literal search");
        equal("Changed", catalog.updateCustomer(customerId, "Changed", "Customer", "010100001").firstName(),
                "Customer update");
        databaseFailure(DatabaseException.Kind.DUPLICATE,
                () -> catalog.createCustomer("Other", "Customer", "010100001"));

        var barber = catalog.createBarber("Test", "North", "010200001");
        var otherBarber = catalog.createBarber("Test", "South", "010200002");
        int barberId = barber.id();
        equal(barber, barberDao.find(barberId).orElseThrow(), "Barber read");
        equal(List.of(barber), barberDao.search("north"), "Barber search");
        equal("Updated", catalog.updateBarber(barberId, "Updated", "North", "010200001").firstName(), "Barber update");

        var service = catalog.createService("Test trim", 30);
        equal(service, serviceDao.find(service.id()).orElseThrow(), "Service read");
        equal(List.of(service), serviceDao.search("test trim"), "Service search");
        equal("Test styling", catalog.updateService(service.id(), "Test styling", 30).name(), "Service update");
        businessFailure("duration", () -> catalog.createService("Invalid duration", 0));

        businessFailure("Price", () -> catalog.createOffering(barberId, service.id(), amount("-1"), amount("50")));
        businessFailure("decimal", () -> catalog.createOffering(barberId, service.id(), amount("10.001"), amount("50")));
        businessFailure("Commission", () -> catalog.createOffering(barberId, service.id(), amount("10"), amount("101")));
        var offering = catalog.createOffering(barberId, service.id(), amount("10.01"), amount("50.00"));
        int offeringId = offering.id();
        var otherOffering = catalog.createOffering(otherBarber.id(), service.id(), amount("20.00"), amount("30.00"));
        equal(offering, offeringDao.find(offeringId).orElseThrow(), "Offering read");
        equal(offering, offeringDao.byBarber(barberId).getFirst().pricing(), "Barber offerings");
        equal(2, offeringDao.byService(service.id()).size(), "Service offerings");
        databaseFailure(DatabaseException.Kind.DUPLICATE,
                () -> catalog.createOffering(barberId, service.id(), amount("10"), amount("50")));

        var slot = scheduling.createAvailability(barberId, FIRST_SLOT, FIRST_SLOT.plusMinutes(30));
        var next = scheduling.createAvailability(barberId, FIRST_SLOT.plusMinutes(30), FIRST_SLOT.plusHours(1));
        var shortSlot = scheduling.createAvailability(barberId, FIRST_SLOT.plusHours(1), FIRST_SLOT.plusHours(1).plusMinutes(20));
        var otherSlot = scheduling.createAvailability(otherBarber.id(), FIRST_SLOT, FIRST_SLOT.plusMinutes(30));
        equal(slot, availabilityDao.find(slot.id()).orElseThrow(), "Availability read");
        equal(shortSlot.end().plusMinutes(1),
                scheduling.updateAvailability(shortSlot.id(), shortSlot.start(), shortSlot.end().plusMinutes(1)).end(),
                "Availability update");
        equal(3, availabilityDao.byBarber(barberId, ALL, true).size(), "Open availability");
        businessFailure("overlaps", () -> scheduling.createAvailability(barberId, FIRST_SLOT.plusMinutes(15), FIRST_SLOT.plusHours(1)));
        businessFailure("overlaps", () -> scheduling.updateAvailability(shortSlot.id(), next.start(), shortSlot.end()));
        businessFailure("before", () -> scheduling.createAvailability(barberId, FIRST_SLOT, FIRST_SLOT));
        businessFailure("same barber", () -> scheduling.book(customerId, offeringId, otherSlot.id(), BookingChannel.PHONE));
        businessFailure("duration", () -> scheduling.book(customerId, offeringId, shortSlot.id(), BookingChannel.PHONE));

        var booked = scheduling.book(customerId, offeringId, slot.id(), BookingChannel.PHONE);
        equal(booked, appointmentDao.find(booked.id()).orElseThrow(), "Appointment read");
        money("10.01", booked.price(), "Booked price");
        money("5.01", booked.commissionAmount(), "Half-up commission rounding");
        equal(2, availabilityDao.byBarber(barberId, ALL, true).size(), "Booked slot filtered");
        businessFailure("already has a booking", () ->
                scheduling.book(customerId, otherOffering.id(), otherSlot.id(), BookingChannel.ONSITE));
        businessFailure("history", () -> scheduling.updateAvailability(slot.id(), slot.start().minusMinutes(1), slot.end()));
        businessFailure("completed", () -> reviews.createReview(booked.id(), 7, null));
        businessFailure("same barber", () -> scheduling.reschedule(booked.id(), otherSlot.id()));
        businessFailure("duration", () -> catalog.updateService(service.id(), "Long styling", 31));
        databaseFailure(DatabaseException.Kind.REFERENCE, () -> catalog.deleteCustomer(customerId));
        databaseFailure(DatabaseException.Kind.REFERENCE, () -> catalog.deleteOffering(offeringId));
        databaseFailure(DatabaseException.Kind.REFERENCE, () -> scheduling.deleteAvailability(slot.id()));
        databaseFailure(DatabaseException.Kind.REFERENCE, () -> catalog.deleteBarber(barberId));
        databaseFailure(DatabaseException.Kind.REFERENCE, () -> catalog.deleteService(service.id()));
        require(availabilityDao.find(next.id()).isPresent(), "Rollback of cascades after restricted delete");

        money("23.55", catalog.updateOfferingPricing(offeringId, amount("23.55"), amount("25.30")).price(), "Offering update");
        var rescheduled = scheduling.reschedule(booked.id(), next.id());
        equal(next.id(), rescheduled.availabilityId(), "Rescheduled slot");
        equal(booked.barberServiceId(), rescheduled.barberServiceId(), "Rescheduled service and barber");
        equal(booked.channel(), rescheduled.channel(), "Rescheduled booking channel");
        equal(booked.price(), rescheduled.price(), "Rescheduled historical price");
        equal(booked.commissionAmount(), rescheduled.commissionAmount(), "Rescheduled historical commission");
        var rebooked = scheduling.book(customerId, offeringId, slot.id(), BookingChannel.PHONE);
        money("23.55", rebooked.price(), "New price after reprice");
        money("5.96", rebooked.commissionAmount(), "New commission after reprice");
        equal(CANCELED, scheduling.changeStatus(rebooked.id(), CANCELED).status(), "Canceled transition");
        businessFailure("upcoming", () -> scheduling.changeStatus(rebooked.id(), COMPLETED));
        var afterCancel = scheduling.book(customerId, offeringId, slot.id(), BookingChannel.PHONE);
        equal(NOT_ATTENDED, scheduling.changeStatus(afterCancel.id(), NOT_ATTENDED).status(), "Not attended transition");
        var afterNoShow = scheduling.book(customerId, offeringId, slot.id(), BookingChannel.ONSITE);
        equal(COMPLETED, scheduling.changeStatus(booked.id(), COMPLETED).status(), "Completed transition");
        equal(COMPLETED, scheduling.changeStatus(booked.id(), COMPLETED).status(), "Idempotent transition");
        businessFailure("upcoming", () -> scheduling.reschedule(booked.id(), slot.id()));
        businessFailure("already has a booking", () -> scheduling.book(1, offeringId, next.id(), BookingChannel.PHONE));
        businessFailure("between 0 and 10", () -> reviews.createReview(booked.id(), 11, null));
        var review = reviews.createReview(booked.id(), 10, "Great service");
        equal(review, reviewDao.find(review.id()).orElseThrow(), "Review read");
        equal(review, reviewDao.byAppointment(booked.id()).orElseThrow(), "Review by appointment");
        equal(List.of(review), reviewDao.byBarber(barberId), "Review by barber");
        equal(0, reviews.updateReview(review.id(), 0, null).rating(), "Review update");
        databaseFailure(DatabaseException.Kind.DUPLICATE, () -> reviews.createReview(booked.id(), 9, null));
        reviews.deleteReview(review.id());
        require(reviewDao.find(review.id()).isEmpty(), "Review delete");
        int cascadeReview = reviews.createReview(booked.id(), 8, null).id();

        scheduling.deleteAppointment(booked.id());
        require(appointmentDao.find(booked.id()).isEmpty(), "Appointment delete");
        require(reviewDao.find(cascadeReview).isEmpty(), "Appointment delete cascades to review");
        scheduling.deleteAppointment(rebooked.id());
        scheduling.deleteAppointment(afterCancel.id());
        scheduling.deleteAppointment(afterNoShow.id());
        scheduling.deleteAvailability(shortSlot.id());
        require(availabilityDao.find(shortSlot.id()).isEmpty(), "Availability delete");
        catalog.deleteOffering(offeringId);
        require(offeringDao.find(offeringId).isEmpty(), "Offering delete");
        catalog.deleteBarber(otherBarber.id());
        require(barberDao.find(otherBarber.id()).isEmpty(), "Barber delete");
        require(availabilityDao.find(otherSlot.id()).isEmpty(), "Barber delete cascades to availability");
        require(offeringDao.find(otherOffering.id()).isEmpty(), "Barber delete cascades to offerings");
        catalog.deleteService(service.id());
        require(serviceDao.find(service.id()).isEmpty(), "Service delete");
        catalog.deleteCustomer(customerId);
        require(customerDao.find(customerId).isEmpty(), "Customer delete");
        catalog.deleteBarber(barberId);
        System.out.println("PASS CRUD on 7 tables, booking rules, availability, pricing, status, reviews, cascades and restrictions");
    }

    private void rollback() {
        String phone = "010100009";
        databaseFailure(DatabaseException.Kind.DUPLICATE, () -> database.write(connection -> {
            customerDao.insert(connection, "Rollback", "Customer", phone);
            barberDao.insert(connection, "Duplicate", "Barber", barberDao.require(connection, 1).phoneNumber());
            return null;
        }));
        require(customerDao.search(phone).isEmpty(), "Earlier insert rolled back after subsequent failure");
        System.out.println("PASS transaction rollback after a verified PostgreSQL constraint error");
    }

    private void concurrentBookingAndIds() throws Exception {
        var otherScheduler = new SchedulingService(new Database());
        var otherCatalog = new CatalogService(new Database());
        var start = FIRST_SLOT.plusDays(1);
        var slot = scheduling.createAvailability(1, start, start.plusMinutes(30));
        var results = race(
                () -> succeeds(() -> scheduling.book(1, 1, slot.id(), BookingChannel.PHONE), "already has a booking"),
                () -> succeeds(() -> otherScheduler.book(2, 1, slot.id(), BookingChannel.PHONE), "already has a booking"));
        equal(1L, results.stream().filter(Boolean::booleanValue).count(), "Concurrent same slot winners");

        var overlapStart = start.plusHours(2);
        var firstOverlap = scheduling.createAvailability(1, overlapStart, overlapStart.plusMinutes(30));
        var secondOverlap = database.write(connection -> availabilityDao.insert(connection, 1,
                overlapStart.plusMinutes(10), overlapStart.plusMinutes(40)));
        results = race(
                () -> succeeds(() -> scheduling.book(1, 1, firstOverlap.id(), BookingChannel.PHONE), "already has a booking"),
                () -> succeeds(() -> otherScheduler.book(2, 1, secondOverlap.id(), BookingChannel.PHONE), "already has a booking"));
        equal(1L, results.stream().filter(Boolean::booleanValue).count(), "Concurrent overlapping barber slots winners");

        var differentBarber = scheduling.createAvailability(2, start.plusHours(1), start.plusHours(1).plusMinutes(30));
        var sameTime = scheduling.createAvailability(1, differentBarber.start(), differentBarber.end());
        results = race(
                () -> succeeds(() -> scheduling.book(3, 1, sameTime.id(), BookingChannel.PHONE), "already has a booking"),
                () -> succeeds(() -> otherScheduler.book(3, 3, differentBarber.id(), BookingChannel.ONSITE), "already has a booking"));
        equal(1L, results.stream().filter(Boolean::booleanValue).count(), "Concurrent same customer winners");

        // Simulate a legacy overlapping slot inserted directly, then use the public booking API.
        Availability legacy = database.write(connection -> availabilityDao.insert(connection, 1,
                start.plusMinutes(10), start.plusMinutes(40)));
        businessFailure("already has a booking", () -> scheduling.book(5, 1, legacy.id(), BookingChannel.ONSITE));
        require(availabilityDao.byBarber(1, DateRange.day(start.toLocalDate()), true).stream()
                .noneMatch(row -> row.id() == legacy.id()), "Overlapping legacy slot filtered from open availability");

        results = race(
                () -> succeeds(() -> scheduling.createAvailability(3, start, start.plusHours(1)), "overlaps"),
                () -> succeeds(() -> otherScheduler.createAvailability(3, start.plusMinutes(10), start.plusHours(2)), "overlaps"));
        equal(1L, results.stream().filter(Boolean::booleanValue).count(), "Concurrent overlapping availability winners");

        var created = race(
                () -> catalog.createCustomer("Concurrent", "One", "010100021"),
                () -> otherCatalog.createCustomer("Concurrent", "Two", "010100022"));
        require(created.get(0).id() != created.get(1).id(), "Concurrent IDs are distinct");
        equal(2, customerDao.search("Concurrent").size(), "Both independent inserts persisted");
        System.out.println("PASS concurrent same slot, barber overlap, customer overlap, availability overlap, and distinct IDs");
    }

    private void disconnectionAndRecovery(String dataDir, String log, String options) throws Exception {
        runPostgres("pg_ctl", "-D", dataDir, "-w", "-m", "fast", "stop");
        try {
            databaseFailure(DatabaseException.Kind.CONNECTION, database::verify);
        } finally {
            runPostgres("pg_ctl", "-D", dataDir, "-w", "-l", log, "-o", options, "start");
        }
        database.verify();
        require(customerDao.find(1).isPresent(), "Original DAO reconnected after restart");
        System.out.println("PASS native server stop, safe connection error, restart, and DAO recovery");
    }

    private static void runPostgres(String... command) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(command).inheritIO().start();
        if (!process.waitFor(30, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new AssertionError("PostgreSQL control command timed out: " + Arrays.toString(command));
        }
        equal(0, process.exitValue(), "PostgreSQL control command exit code");
    }

    private static <T> List<T> race(Callable<T> first, Callable<T> second) throws Exception {
        var barrier = new CyclicBarrier(2);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var a = executor.submit(() -> {
                barrier.await(5, TimeUnit.SECONDS);
                return first.call();
            });
            var b = executor.submit(() -> {
                barrier.await(5, TimeUnit.SECONDS);
                return second.call();
            });
            return List.of(a.get(25, TimeUnit.SECONDS), b.get(25, TimeUnit.SECONDS));
        }
    }

    private static boolean succeeds(Runnable action, String expectedConflict) {
        try {
            action.run();
            return true;
        } catch (BusinessException error) {
            require(error.getMessage().contains(expectedConflict), "Unexpected concurrent error: " + error.getMessage());
            return false;
        }
    }

    private static void businessFailure(String expected, Runnable action) {
        require(!succeeds(action, expected), "Expected a business rule to reject the operation: " + expected);
    }

    private static DatabaseException databaseFailure(DatabaseException.Kind expected, Runnable action) {
        try {
            action.run();
        } catch (DatabaseException error) {
            equal(expected, error.kind(), "Database error kind (" + error.sqlState() + ")");
            return error;
        }
        throw new AssertionError("Expected database error " + expected);
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }

    private static void money(String expected, BigDecimal actual, String message) {
        require(amount(expected).compareTo(actual) == 0, message + " expected " + expected + ", got " + actual);
    }

    private static void equal(Object expected, Object actual, String message) {
        require(expected.equals(actual), message + " expected " + expected + ", got " + actual);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
