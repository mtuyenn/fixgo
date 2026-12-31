package com.fixgo.model;

import com.fixgo.util.JpaUtil;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;

import java.util.Map;

// Mỗi lớp kiểm thử mở một CSDL H2 trống, đóng lại sau khi chạy hết các bài của lớp.
abstract class DatabaseTest {
    @BeforeAll
    static void openDatabase() {
        JpaUtil.init(Map.of(
                "jakarta.persistence.jdbc.driver", "org.h2.Driver",
                "jakarta.persistence.jdbc.url", "jdbc:h2:mem:fixgo_test;MODE=PostgreSQL;LOCK_TIMEOUT=5000",
                "jakarta.persistence.jdbc.user", "sa",
                "jakarta.persistence.jdbc.password", "",
                "hibernate.hbm2ddl.auto", "create-drop",
                "hibernate.show_sql", "false"
        ));
    }

    @AfterAll
    static void closeDatabase() {
        JpaUtil.shutdown();
    }
}
