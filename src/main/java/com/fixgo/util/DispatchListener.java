package com.fixgo.util;

import com.fixgo.service.DispatchService;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;

import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class DispatchListener implements ServletContextListener {
    private ScheduledExecutorService scheduler;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        ServletContext context = event.getServletContext();
        scheduler = Executors.newSingleThreadScheduledExecutor(); // tạo 1 luồng nền của java
        scheduler.scheduleWithFixedDelay(() -> {
            try {
                LocalDateTime now = DispatchService.now();
                DispatchService.cancelLateAcceptedOrders(now); // hủy các đơn đã quá giờ hẹn mà thợ nhận chưa xuất phát đi
                DispatchService.processPendingOrders(now); // rà các đơn đang tìm thợ
            } catch (RuntimeException e) {
                context.log("Lỗi khi rà đơn chờ nhận", e);
            }
        }, 0, 5, TimeUnit.SECONDS);
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }
}
