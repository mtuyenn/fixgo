package com.fixgo.model.dto;

public record CustomerOrderRowDTO(
        long orderId,
        String code,
        String services,
        String date,
        String dateIso,
        String status
) {}
