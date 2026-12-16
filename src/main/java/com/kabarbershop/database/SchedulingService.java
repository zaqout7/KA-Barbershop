package com.kabarbershop.database;

import com.kabarbershop.model.Appointment;
import com.kabarbershop.model.AppointmentStatus;
import com.kabarbershop.model.Availability;
import com.kabarbershop.model.Barber;
import com.kabarbershop.model.BarberService;
import com.kabarbershop.model.BookingChannel;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class SchedulingService {
    private final Database database;
    private final CustomerDao customers;
    private final BarberDao barbers;
    private final ServiceDao services;
    private final BarberServiceDao offerings;
    private final AvailabilityDao availability;
    private final AppointmentDao appointments;

    public SchedulingService(Database database) {
        this.database = database;
        customers = new CustomerDao(database);
        barbers = new BarberDao(database);
        services = new ServiceDao(database);
        offerings = new BarberServiceDao(database);
        availability = new AvailabilityDao(database);
        appointments = new AppointmentDao(database);
    }

    public Availability createAvailability(int barberId, LocalDateTime start, LocalDateTime end) {
        validateWindow(start, end);
        return database.write(connection -> {
            barbers.require(connection, barberId);
            rejectOverlappingWindow(connection, barberId, start, end, null);
            return availability.insert(connection, barberId, start, end);
        });
    }

    public record Window(LocalDateTime start, LocalDateTime end) {}

    public List<Availability> createAvailabilityBatch(Barber barber, List<Window> windows) {
        List<Window> batch = List.copyOf(windows);
        if (batch.isEmpty()) throw new BusinessException("Add at least one slot.");
        return database.write(connection -> {
            if (!barbers.require(connection, barber.id()).equals(barber)) {
                throw new BusinessException("This barber changed. Reopen the form and review the selected barber.");
            }
            List<Availability> result = new ArrayList<>(batch.size());
            for (Window window : batch) {
                validateWindow(window.start(), window.end());
                rejectOverlappingWindow(connection, barber.id(), window.start(), window.end(), null);
                result.add(availability.insert(connection, barber.id(), window.start(), window.end()));
            }
            return List.copyOf(result);
        });
    }

    public Availability updateAvailability(int id, LocalDateTime start, LocalDateTime end) {
        return updateAvailability(id, null, start, end);
    }

    public Availability updateAvailability(Availability shown, LocalDateTime start, LocalDateTime end) {
        return updateAvailability(shown.id(), shown, start, end);
    }

    private Availability updateAvailability(int id, Availability shown, LocalDateTime start, LocalDateTime end) {
        validateWindow(start, end);
        return database.write(connection -> {
            Availability existing = availability.require(connection, id);
            requireUnchangedSlot(shown, existing);
            if (existing.start().equals(start) && existing.end().equals(end)) {
                return existing;
            }
            if (availability.hasAppointments(connection, id)) {
                throw new BusinessException("This slot has appointment history. Create a new slot and reschedule instead.");
            }
            rejectOverlappingWindow(connection, existing.barberId(), start, end, id);
            return availability.update(connection, id, start, end);
        });
    }

    public void deleteAvailability(int id) {
        deleteAvailability(id, null);
    }

    public void deleteAvailability(Availability shown) {
        deleteAvailability(shown.id(), shown);
    }

    private void deleteAvailability(int id, Availability shown) {
        database.write(connection -> {
            if (shown != null) requireUnchangedSlot(shown, availability.require(connection, id));
            if (availability.hasAppointments(connection, id)) {
                throw new BusinessException("This slot has appointment history and cannot be deleted.");
            }
            availability.delete(connection, id);
            return null;
        });
    }

    public record Quote(BigDecimal price, BigDecimal commission) {}

    public static Quote quote(BarberService offering) {
        BigDecimal price = CatalogService.validatePrice(offering.price());
        BigDecimal rate = CatalogService.validateCommissionRate(offering.commissionRate());
        return new Quote(price, price.multiply(rate).movePointLeft(2).setScale(2, RoundingMode.HALF_UP));
    }

    public Appointment book(int customerId, int offeringId, int availabilityId, BookingChannel channel) {
        return book(customerId, offeringId, availabilityId, channel, null);
    }

    public Appointment book(int customerId, int offeringId, int availabilityId, BookingChannel channel, Quote accepted) {
        return database.write(connection -> {
            customers.require(connection, customerId);
            return book(connection, customerId, offeringId, null, availabilityId, null, channel, accepted);
        });
    }

    public Appointment book(int customerId, int offeringId, Availability selected, BookingChannel channel, Quote accepted) {
        return database.write(connection -> {
            customers.require(connection, customerId);
            return book(connection, customerId, offeringId, null, selected.id(), selected, channel, accepted);
        });
    }

    public Appointment bookNewCustomer(String firstName, String lastName, String phone, int offeringId,
                                       int availabilityId, BookingChannel channel, Quote accepted) {
        return bookNewCustomer(firstName, lastName, phone, offeringId, null, availabilityId, null, channel, accepted);
    }

    public Appointment bookNewCustomer(String firstName, String lastName, String phone, int offeringId,
                                       Availability selected, BookingChannel channel, Quote accepted) {
        return bookNewCustomer(firstName, lastName, phone, offeringId, null, selected.id(), selected, channel, accepted);
    }

    public Appointment book(int customerId, BarberService offering, Availability slot, BookingChannel channel) {
        return database.write(connection -> {
            customers.require(connection, customerId);
            return book(connection, customerId, offering.id(), offering, slot.id(), slot, channel, quote(offering));
        });
    }

    public Appointment bookNewCustomer(String firstName, String lastName, String phone, BarberService offering,
                                       Availability slot, BookingChannel channel) {
        return bookNewCustomer(firstName, lastName, phone, offering.id(), offering, slot.id(), slot,
                channel, quote(offering));
    }

    private Appointment bookNewCustomer(String firstName, String lastName, String phone, int offeringId,
                                        BarberService expected, int availabilityId, Availability selected, BookingChannel channel, Quote accepted) {
        return database.write(connection -> {
            var customer = CatalogService.insertCustomer(connection, customers, firstName, lastName, phone);
            return book(connection, customer.id(), offeringId, expected, availabilityId, selected, channel, accepted);
        });
    }

    private Appointment book(Connection connection, int customerId, int offeringId, BarberService expected, int availabilityId,
                             Availability selected, BookingChannel channel, Quote accepted) throws SQLException {
        if (channel == null) {
            throw new BusinessException("Choose a booking channel.");
        }
        BarberService offering = offerings.require(connection, offeringId);
        if (expected != null && (expected.barberId() != offering.barberId() || expected.serviceId() != offering.serviceId())) {
            throw new BusinessException("The service assignment changed. Refresh the booking choices.");
        }
        Availability slot = availability.require(connection, availabilityId);
        requireUnchangedSlot(selected, slot);
        validateBooking(connection, customerId, offering, slot, null);
        Quote current = quote(offering);
        if (accepted != null && (current.price().compareTo(accepted.price()) != 0
                || current.commission().compareTo(accepted.commission()) != 0)) {
            throw new BusinessException("Pricing changed. Refresh the choices and review the current price.");
        }
        return appointments.insert(connection, customerId, offeringId, availabilityId, channel,
                current.price(), current.commission());
    }

    public List<Availability> compatibleSlots(int offeringId, Integer customerId, Integer excludedAppointmentId) {
        return compatibleSlots(offeringId, customerId, excludedAppointmentId, null);
    }

    public List<Availability> compatibleSlots(int offeringId, Integer customerId, Integer excludedAppointmentId,
                                             LocalDateTime notBefore) {
        return database.read(connection -> {
            BarberService offering = offerings.require(connection, offeringId);
            int minutes = services.require(connection, offering.serviceId()).durationMinutes();
            return availability.compatible(connection, offering.barberId(), minutes, customerId,
                    excludedAppointmentId, notBefore);
        });
    }

    /** The shown reservation and underlying slot snapshots. An ordinary slot is kept whole. */
    public record BookingTime(List<Availability> pieces, LocalDateTime end) {
        public BookingTime {
            pieces = List.copyOf(pieces);
            if (pieces.isEmpty()) throw new IllegalArgumentException("Choose a time slot.");
        }

        public LocalDateTime start() { return pieces.getFirst().start(); }
        public boolean extendsSlot() { return pieces.size() > 1; }
    }

    public List<BookingTime> bookingTimes(int offeringId, Integer customerId, Integer excludedAppointmentId,
                                          LocalDateTime notBefore) {
        return database.read(connection -> {
            BarberService offering = offerings.require(connection, offeringId);
            int minutes = services.require(connection, offering.serviceId()).durationMinutes();
            var pieces = availability.pieces(connection, offering.barberId(), customerId, excludedAppointmentId, notBefore);
            var result = new ArrayList<BookingTime>();
            // Each unreferenced run ends at history, a gap, or an overlap. Finding the end once avoids rescanning long runs.
            int runEnd = 0;
            int lastPiece = 0;
            for (int i = 0; i < pieces.size(); i++) {
                var first = pieces.get(i);
                var slot = first.slot();
                var requiredEnd = slot.start().plusMinutes(minutes);
                if (!slot.end().isBefore(requiredEnd)) {
                    result.add(new BookingTime(List.of(slot), slot.end()));
                } else if (!first.historical()) {
                    if (i >= runEnd) {
                        runEnd = i + 1;
                        while (runEnd < pieces.size() && !pieces.get(runEnd).historical()
                                && pieces.get(runEnd - 1).slot().end().equals(pieces.get(runEnd).slot().start())) runEnd++;
                        lastPiece = i;
                    }
                    if (pieces.get(runEnd - 1).slot().end().isBefore(requiredEnd)) continue;
                    lastPiece = Math.max(lastPiece, i);
                    while (pieces.get(lastPiece).slot().end().isBefore(requiredEnd)) lastPiece++;
                    result.add(new BookingTime(pieces.subList(i, lastPiece + 1).stream()
                            .map(AvailabilityDao.Piece::slot).toList(), requiredEnd));
                }
            }
            return List.copyOf(result);
        });
    }

    public Appointment book(int customerId, BarberService offering, BookingTime time, BookingChannel channel) {
        return database.write(connection -> {
            customers.require(connection, customerId);
            return bookAt(connection, customerId, offering, time, channel);
        });
    }

    public Appointment bookNewCustomer(String firstName, String lastName, String phone, BarberService offering,
                                       BookingTime time, BookingChannel channel) {
        return database.write(connection -> {
            var customer = CatalogService.insertCustomer(connection, customers, firstName, lastName, phone);
            return bookAt(connection, customer.id(), offering, time, channel);
        });
    }

    private Appointment bookAt(Connection connection, int customer, BarberService offering, BookingTime time,
                               BookingChannel channel) throws SQLException {
        Availability slot = materialize(connection, time, offering);
        return book(connection, customer, offering.id(), offering, slot.id(), slot, channel, quote(offering));
    }

    public Appointment reschedule(Appointment shown, BookingTime time) {
        return database.write(connection -> {
            var current = appointments.require(connection, shown.id());
            requireUnchangedAppointment(shown, current);
            requireUpcoming(current);
            var offering = offerings.require(connection, current.barberServiceId());
            var original = availability.require(connection, current.availabilityId());
            if (offering.barberId() != original.barberId()) {
                throw new BusinessException("The original appointment has conflicting barber records. Resolve them first.");
            }
            Availability target = materialize(connection, time, offering);
            validateBooking(connection, current.customerId(), offering, target, current.id());
            return appointments.reschedule(connection, current.id(), target.id());
        });
    }

    private Availability materialize(Connection connection, BookingTime time, BarberService expected) throws SQLException {
        var first = time.pieces().getFirst();
        if (!time.extendsSlot()) {
            var existing = availability.require(connection, first.id());
            requireUnchangedSlot(first, existing);
            if (!time.end().equals(first.end())) throw new BusinessException("The time slot changed. Refresh your choices.");
            return existing;
        }

        AvailabilityDao.lockForWrite(connection);
        try (var lock = connection.prepareStatement("LOCK TABLE appointment IN SHARE ROW EXCLUSIVE MODE")) {
            lock.execute();
        }
        var offering = offerings.require(connection, expected.id());
        if (offering.barberId() != expected.barberId() || offering.serviceId() != expected.serviceId()) {
            throw new BusinessException("The service assignment changed. Refresh the booking choices.");
        }
        int minutes = services.require(connection, offering.serviceId()).durationMinutes();
        if (!time.end().equals(first.start().plusMinutes(minutes))) {
            throw new BusinessException("The service duration changed. Refresh the booking choices.");
        }
        LocalDateTime previousEnd = first.start();
        for (Availability shown : time.pieces()) {
            var current = availability.require(connection, shown.id());
            requireUnchangedSlot(shown, current);
            if (current.barberId() != offering.barberId() || !current.start().equals(previousEnd)
                    || !current.start().isBefore(time.end()) || availability.hasAppointments(connection, shown.id())) {
                throw new BusinessException("The adjacent slots changed or have appointment history. Choose another time.");
            }
            previousEnd = current.end();
        }
        if (previousEnd.isBefore(time.end())) throw new BusinessException("The selected time is no longer long enough.");
        for (int i = 1; i < time.pieces().size(); i++) availability.delete(connection, time.pieces().get(i).id());
        rejectOverlappingWindow(connection, first.barberId(), first.start(), time.end(), first.id());
        var result = availability.update(connection, first.id(), first.start(), time.end());
        if (previousEnd.isAfter(time.end())) {
            rejectOverlappingWindow(connection, first.barberId(), time.end(), previousEnd, null);
            availability.insert(connection, first.barberId(), time.end(), previousEnd);
        }
        return result;
    }

    public Appointment reschedule(int appointmentId, int newAvailabilityId) {
        return reschedule(appointmentId, null, newAvailabilityId, null);
    }

    public Appointment reschedule(Appointment shown, Availability selected) {
        return reschedule(shown.id(), shown, selected.id(), selected);
    }

    private Appointment reschedule(int appointmentId, Appointment shown, int newAvailabilityId, Availability selected) {
        return database.write(connection -> {
            Appointment existing = appointments.require(connection, appointmentId);
            requireUnchangedAppointment(shown, existing);
            requireUpcoming(existing);
            BarberService offering = offerings.require(connection, existing.barberServiceId());
            Availability original = availability.require(connection, existing.availabilityId());
            if (offering.barberId() != original.barberId()) {
                throw new BusinessException("The original appointment has conflicting barber records. Resolve them first.");
            }
            Availability target = availability.require(connection, newAvailabilityId);
            requireUnchangedSlot(selected, target);
            validateBooking(connection, existing.customerId(), offering, target, appointmentId);
            return appointments.reschedule(connection, appointmentId, newAvailabilityId);
        });
    }

    /** Upcoming can become completed, canceled, or not attended. Terminal states are immutable. */
    public Appointment changeStatus(int appointmentId, AppointmentStatus status) {
        return changeStatus(appointmentId, null, status);
    }

    public Appointment changeStatus(Appointment shown, AppointmentStatus status) {
        return changeStatus(shown.id(), shown, status);
    }

    private Appointment changeStatus(int appointmentId, Appointment shown, AppointmentStatus status) {
        if (status == null) {
            throw new BusinessException("Choose an appointment status.");
        }
        return database.write(connection -> {
            Appointment existing = appointments.require(connection, appointmentId);
            requireUnchangedAppointment(shown, existing);
            if (existing.status() == status) {
                return existing;
            }
            requireUpcoming(existing);
            if (status == AppointmentStatus.COMPLETED) {
                validateBooking(connection, existing.customerId(),
                        offerings.require(connection, existing.barberServiceId()),
                        availability.require(connection, existing.availabilityId()), appointmentId);
            }
            return appointments.changeStatus(connection, appointmentId, status);
        });
    }

    public void deleteAppointment(int id) {
        database.write(connection -> {
            appointments.delete(connection, id);
            return null;
        });
    }

    private static void requireUnchangedSlot(Availability selected, Availability current) {
        if (selected != null && !selected.equals(current)) {
            throw new BusinessException("This time slot changed. Refresh the choices and review the new time.");
        }
    }

    private static void requireUnchangedAppointment(Appointment shown, Appointment current) {
        if (shown != null && !shown.equals(current)) {
            throw new BusinessException("This appointment changed. Close this dialog and refresh the appointment list.");
        }
    }

    private static void requireUpcoming(Appointment appointment) {
        if (appointment.status() != AppointmentStatus.UPCOMING) {
            throw new BusinessException("Only an upcoming appointment can be rescheduled or change status.");
        }
    }

    private static void validateWindow(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null || !start.isBefore(end)) {
            throw new BusinessException("The slot must start before it ends.");
        }
        if (start.getNano() % 1000 != 0 || end.getNano() % 1000 != 0) {
            throw new BusinessException("Availability times must use microsecond precision or less.");
        }
    }

    private void rejectOverlappingWindow(Connection connection, int barberId, LocalDateTime start,
                                         LocalDateTime end, Integer excludedId) throws SQLException {
        if (availability.overlaps(connection, barberId, start, end, excludedId)) {
            throw new BusinessException("This availability overlaps another slot for the barber.");
        }
    }

    private void validateBooking(Connection connection, int customerId, BarberService offering,
                                 Availability slot, Integer excludedId) throws SQLException {
        if (offering.barberId() != slot.barberId()) {
            throw new BusinessException("The service offering and availability must belong to the same barber.");
        }
        int minutes = services.require(connection, offering.serviceId()).durationMinutes();
        if (Duration.between(slot.start(), slot.end()).compareTo(Duration.ofMinutes(minutes)) < 0) {
            throw new BusinessException("The service duration does not fit the selected slot.");
        }
        if (appointments.conflicts(connection, customerId, slot, excludedId)) {
            throw new BusinessException("The barber or customer already has a booking during this slot.");
        }
    }
}
