package com.kabarbershop.model;

import java.math.BigDecimal;

public record BarberService(int id, int barberId, int serviceId, BigDecimal price, BigDecimal commissionRate) {}
