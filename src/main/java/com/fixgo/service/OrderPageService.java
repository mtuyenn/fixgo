package com.fixgo.service;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class OrderPageService {
    private final CustomerOrderListService orderListService = new CustomerOrderListService();

    public Map<String, Object> orderList(long customerId, String keyword, String selectedPeriod,
                                         String fromValue, String toValue) {
        String query = Objects.toString(keyword, "").strip();
        String from = Objects.toString(fromValue, "");
        String to = Objects.toString(toValue, "");
        String period = Objects.toString(selectedPeriod, from.isBlank() && to.isBlank() ? "all" : "custom");
        var attributes = new HashMap<String, Object>(Map.of(
                "listQuery", query, "listFrom", from, "listTo", to, "listPeriod", period, "orderListPage", true
        ));
        try {
            attributes.put("orderRows", orderListService.list(customerId, query, period, from, to));
        } catch (IllegalArgumentException e) {
            attributes.put("listError", e.getMessage());
        }
        return attributes;
    }
}
