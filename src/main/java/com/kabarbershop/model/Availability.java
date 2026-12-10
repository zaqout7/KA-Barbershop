package com.kabarbershop.model;

import java.time.LocalDateTime;

public record Availability(int id, int barberId, LocalDateTime start, LocalDateTime end) {}
