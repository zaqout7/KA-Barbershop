package com.kabarbershop.database;

import com.kabarbershop.model.Appointment;
import com.kabarbershop.model.AppointmentStatus;
import com.kabarbershop.model.Availability;
import com.kabarbershop.model.BarberService;
import com.kabarbershop.model.BookingChannel;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;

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

    public Availability updateAvailability(int id, LocalDateTime start, LocalDateTime end) {
        validateWindow(start, end);
        return database.write(connection -> {
            Availability existing = availability.require(connection, id);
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
        database.write(connection -> {
            availability.delete(connection, id);
            return null;
        });
    }

    public Appointment book(int customerId, int offeringId, int availabilityId, BookingChannel channel) {
        if (channel == null) {
            throw new BusinessException("Choose a booking channel.");
        }
        return database.write(connection -> {
            customers.require(connection, customerId);
            BarberService offering = offerings.require(connection, offeringId);
            Availability slot = availability.require(connection, availabilityId);
            validateBooking(connection, customerId, offering, slot, null);
            BigDecimal price = CatalogService.validatePrice(offering.price());
            BigDecimal rate = CatalogService.validateCommissionRate(offering.commissionRate());
            BigDecimal commission = price.multiply(rate).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
            return appointments.insert(connection, customerId, offeringId, availabilityId, channel, price, commission);
        });
    }

    public Appointment reschedule(int appointmentId, int newAvailabilityId) {
        return database.write(connection -> {
            Appointment existing = appointments.require(connection, appointmentId);
            requireUpcoming(existing);
            BarberService offering = offerings.require(connection, existing.barberServiceId());
            Availability original = availability.require(connection, existing.availabilityId());
            if (offering.barberId() != original.barberId()) {
                throw new BusinessException("The original appointment has conflicting barber records. Resolve them first.");
            }
            Availability target = availability.require(connection, newAvailabilityId);
            validateBooking(connection, existing.customerId(), offering, target, appointmentId);
            return appointments.reschedule(connection, appointmentId, newAvailabilityId);
        });
    }

    /** Upcoming can become completed, canceled, or not attended. Terminal states are immutable. */
    public Appointment changeStatus(int appointmentId, AppointmentStatus status) {
        if (status == null) {
            throw new BusinessException("Choose an appointment status.");
        }
        return database.write(connection -> {
            Appointment existing = appointments.require(connection, appointmentId);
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
