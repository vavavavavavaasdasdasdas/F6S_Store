package com.example.demodatn.service.donhang;

// Service xử lý logic nghiệp vụ cho OrderStatusChangedEvent
public record OrderStatusChangedEvent(
        Integer orderId,
        String status,
        String note,
        String carrier,
        String trackingCode
) {}
