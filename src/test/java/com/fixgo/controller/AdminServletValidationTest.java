package com.fixgo.controller;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AdminServletValidationTest {
    @Test
    void validatesServiceFields() {
        assertTrue(AdminServlet.isValidService("Vệ sinh", new BigDecimal("120000.00"), 30));
        assertFalse(AdminServlet.isValidService(" ", BigDecimal.TEN, 30));
        assertFalse(AdminServlet.isValidService("a".repeat(256), BigDecimal.TEN, 30));
        assertFalse(AdminServlet.isValidService("Dịch vụ", new BigDecimal("-1"), 30));
        assertFalse(AdminServlet.isValidService("Dịch vụ", new BigDecimal("1.234"), 30));
        assertFalse(AdminServlet.isValidService("Dịch vụ", new BigDecimal("10000000000000"), 30));
        assertFalse(AdminServlet.isValidService("Dịch vụ", BigDecimal.TEN, 0));
    }
}
