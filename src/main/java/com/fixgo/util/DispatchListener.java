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
        scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleWithFixedDelay(() -> {
            try {
                LocalDateTime now = DispatchService.now();
                DispatchService.cancelLateAcceptedOrders(now);
                DispatchService.processPendingOrders(now);
            } catch (RuntimeException e) {
                context.log("Lỗi khi rà đơn chờ nhận", e);
            }
        }, 0, 5, TimeUnit.SECONDS);
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (scheduler == null) {
            return;
        }
        scheduler.shutdownNow();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                event.getServletContext().log("Tác vụ phân đơn chưa dừng sau 5 giây");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
