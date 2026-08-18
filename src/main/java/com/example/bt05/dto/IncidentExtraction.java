package com.example.bt05.dto;

/**
 * Record bóc tách thô từ tin nhắn của tài xế (qua BeanOutputConverter).
 */
public record IncidentExtraction(
    String orderCode,
    String licensePlate,
    String incidentType,
    String urgency,
    String description,
    String time
) {
}