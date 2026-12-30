package com.fixgo.model.enumeration;

import java.util.List;

public enum OrderProcessingStatus {
    PENDING_ACCEPTANCE, ACCEPTED, ON_THE_WAY, IN_PROGRESS, COMPLETED, CANCELLED;

    public static final List<OrderProcessingStatus> ACTIVE = List.of(ACCEPTED, ON_THE_WAY, IN_PROGRESS);
}
