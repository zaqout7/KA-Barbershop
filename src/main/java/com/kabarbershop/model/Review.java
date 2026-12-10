package com.kabarbershop.model;

public record Review(int id, int appointmentId, int rating, String comments) {}
