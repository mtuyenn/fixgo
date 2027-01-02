package com.fixgo.util;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;

import java.util.Map;

public class JpaContextListener implements ServletContextListener {

    // mở JPA ngay khi Tomcat chạy để tạo bảng và báo lỗi sớm nếu sai cấu hình
    @Override
    public void contextInitialized(ServletContextEvent sce) {
        JpaUtil.init(Map.of());
    } //kết nối PostgreSQL và tạo bảng nếu chưa có

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        JpaUtil.shutdown();
    }
}
