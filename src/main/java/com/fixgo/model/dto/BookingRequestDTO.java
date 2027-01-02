package com.fixgo.model.dto;

public record BookingRequestDTO(
        String[] serviceIds,
        String[] quantities,
        String[] prices,
        String locationSource,
        String address,
        String latitude,
        String longitude,
        String bookingType,
        String date,
        String time
) {}
