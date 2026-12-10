package com.kabarbershop.model;

import java.math.BigDecimal;

public record Appointment(int id, int customerId, int barberServiceId, int availabilityId,
                          AppointmentStatus status, BookingChannel channel,
                          BigDecimal price, BigDecimal commissionAmount) {}
