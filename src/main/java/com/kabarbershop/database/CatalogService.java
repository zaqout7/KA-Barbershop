package com.kabarbershop.database;

import com.kabarbershop.model.Barber;
import com.kabarbershop.model.BarberService;
import com.kabarbershop.model.Customer;
import com.kabarbershop.model.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;

public final class CatalogService {
    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");
    private static final BigDecimal MAX_RATE = new BigDecimal("100.00");

    private final Database database;
    private final CustomerDao customers;
    private final BarberDao barbers;
    private final ServiceDao services;
    private final BarberServiceDao offerings;

    public CatalogService(Database database) {
        this.database = database;
        customers = new CustomerDao(database);
        barbers = new BarberDao(database);
        services = new ServiceDao(database);
        offerings = new BarberServiceDao(database);
    }

    public Customer createCustomer(String firstName, String lastName, String phone) {
        return database.write(connection -> insertCustomer(connection, customers, firstName, lastName, phone));
    }

    static Customer insertCustomer(Connection connection, CustomerDao customers,
                                   String firstName, String lastName, String phone) throws SQLException {
        String number = requiredText("Phone number", phone, 15);
        customers.requireUnusedPhone(connection, number, null);
        return customers.insert(connection, requiredText("First name", firstName, 50),
                requiredText("Last name", lastName, 50), number);
    }

    public Customer updateCustomer(int id, String firstName, String lastName, String phone) {
        return database.write(connection -> {
            String number = requiredText("Phone number", phone, 15);
            if (!number.equals(customers.require(connection, id).phoneNumber())) {
                customers.requireUnusedPhone(connection, number, id);
            }
            return customers.update(connection, id, requiredText("First name", firstName, 50),
                    requiredText("Last name", lastName, 50), number);
        });
    }

    public void deleteCustomer(int id) {
        delete(customers, id);
    }

    public Barber createBarber(String firstName, String lastName, String phone) {
        return createBarber(firstName, lastName, phone, null);
    }

    public Barber createBarber(String firstName, String lastName, String phone, java.time.LocalDate scheduleFrom) {
        return database.write(connection -> {
            var barber = barbers.insert(connection, requiredText("First name", firstName, 50),
                    requiredText("Last name", lastName, 50), requiredText("Phone number", phone, 15));
            if (scheduleFrom != null) WorkingHoursService.defaults(connection, java.util.List.of(barber.id()), scheduleFrom);
            return barber;
        });
    }

    public Barber updateBarber(int id, String firstName, String lastName, String phone) {
        return database.write(connection -> barbers.update(connection, id,
                requiredText("First name", firstName, 50), requiredText("Last name", lastName, 50),
                requiredText("Phone number", phone, 15)));
    }

    public void deleteBarber(int id) {
        deleteBarber(id, null);
    }

    public void deleteBarber(Barber shown) {
        deleteBarber(shown.id(), shown);
    }

    private void deleteBarber(int id, Barber shown) {
        database.write(connection -> {
            if (shown != null && !shown.equals(barbers.require(connection, id))) {
                throw new BusinessException("This barber changed. Refresh the directory and review the selection.");
            }
            if (JdbcDao.exists(connection, """
                    SELECT 1 FROM appointment a
                    JOIN availability av ON av.availability_id = a.availability_id
                    JOIN barber_service bs ON bs.barber_service_id = a.barber_service_id
                    WHERE av.barber_id = ? OR bs.barber_id = ? LIMIT 1
                    """, id, id)) {
                throw new BusinessException("This barber has appointment history. Keep the barber to preserve appointments and financial records.");
            }
            barbers.delete(connection, id);
            return null;
        });
    }

    public Service createService(String name, int durationMinutes) {
        validateDuration(durationMinutes);
        return database.write(connection ->
                services.insert(connection, requiredText("Service name", name, 50), durationMinutes));
    }

    public Service updateService(int id, String name, int durationMinutes) {
        validateDuration(durationMinutes);
        return database.write(connection -> {
            Service existing = services.require(connection, id);
            if (durationMinutes != existing.durationMinutes()
                    && services.hasShorterUpcomingSlot(connection, id, durationMinutes)) {
                throw new BusinessException("This duration would exceed an upcoming appointment's slot.");
            }
            return services.update(connection, id, requiredText("Service name", name, 50), durationMinutes);
        });
    }

    public void deleteService(int id) {
        delete(services, id);
    }

    public BarberService createOffering(int barberId, int serviceId, BigDecimal price, BigDecimal commissionRate) {
        BigDecimal amount = validatePrice(price);
        BigDecimal rate = validateCommissionRate(commissionRate);
        return database.write(connection -> {
            barbers.require(connection, barberId);
            services.require(connection, serviceId);
            return offerings.insert(connection, barberId, serviceId, amount, rate);
        });
    }

    public BarberService createOffering(Barber barber, Service service, BigDecimal price, BigDecimal commissionRate) {
        BigDecimal amount = validatePrice(price);
        BigDecimal rate = validateCommissionRate(commissionRate);
        return database.write(connection -> {
            if (!barber.equals(barbers.require(connection, barber.id()))
                    || !service.equals(services.require(connection, service.id()))) {
                throw new BusinessException("The barber or service changed. Reopen the assignment and review your choices.");
            }
            return offerings.insert(connection, barber.id(), service.id(), amount, rate);
        });
    }

    public BarberService updateOfferingPricing(int id, BigDecimal price, BigDecimal commissionRate) {
        BigDecimal amount = validatePrice(price);
        BigDecimal rate = validateCommissionRate(commissionRate);
        return database.write(connection -> offerings.updatePricing(connection, id, amount, rate));
    }

    public void deleteOffering(int id) {
        delete(offerings, id);
    }

    private void delete(JdbcDao<?> dao, int id) {
        database.write(connection -> {
            dao.delete(connection, id);
            return null;
        });
    }

    private static String requiredText(String label, String text, int maxLength) {
        if (text == null || text.isBlank()) {
            throw new BusinessException(label + " is required.");
        }
        String cleaned = text.strip();
        if (cleaned.codePointCount(0, cleaned.length()) > maxLength) {
            throw new BusinessException(label + " must be at most " + maxLength + " characters.");
        }
        return cleaned;
    }

    private static void validateDuration(int durationMinutes) {
        if (durationMinutes <= 0) {
            throw new BusinessException("Service duration must be greater than zero minutes.");
        }
    }

    static BigDecimal validatePrice(BigDecimal price) {
        if (price == null || price.signum() <= 0 || price.compareTo(MAX_PRICE) > 0) {
            throw new BusinessException("Price must be between ILS 0.01 and ILS 99,999,999.99.");
        }
        return toTwoDecimals("Price", price);
    }

    static BigDecimal validateCommissionRate(BigDecimal rate) {
        if (rate == null || rate.signum() < 0 || rate.compareTo(MAX_RATE) > 0) {
            throw new BusinessException("Commission rate must be between 0 and 100 percent.");
        }
        return toTwoDecimals("Commission rate", rate);
    }

    private static BigDecimal toTwoDecimals(String label, BigDecimal amount) {
        try {
            return amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException error) {
            throw new BusinessException(label + " must have at most two decimal places.");
        }
    }
}
