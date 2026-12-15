package com.fixgo.util;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

@WebListener
public class JpaContextListener implements ServletContextListener {

    // mở JPA ngay khi Tomcat chạy để tạo bảng và báo lỗi sớm nếu sai cấu hình
    @Override
    public void contextInitialized(ServletContextEvent sce) {
        JpaUtil.getEmFactory();
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        JpaUtil.shutdown();
    }
}
