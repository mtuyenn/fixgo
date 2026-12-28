package com.fixgo.model;

import com.fixgo.controller.WalletServlet;
import com.fixgo.model.dao.WalletDAO;
import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Persistence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

// kiểm thử chức năng xem số dư, rút tiền mô phỏng và khóa đồng thời trên ví thợ (UC14, BR10)
class WalletDAOTest {

    private static EntityManagerFactory testEmf;
    private final WalletDAO walletDAO = new WalletDAO();

    @BeforeAll
    static void initH2() throws Exception {
        Map<String, Object> props = new HashMap<>();
        props.put("jakarta.persistence.jdbc.driver", "org.h2.Driver");
        props.put("jakarta.persistence.jdbc.url",
                "jdbc:h2:mem:fixgo_wallet_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=5000");
        props.put("jakarta.persistence.jdbc.user", "sa");
        props.put("jakarta.persistence.jdbc.password", "");
        props.put("hibernate.hbm2ddl.auto", "create-drop");
        props.put("hibernate.show_sql", "false");
        testEmf = Persistence.createEntityManagerFactory("fixgoPU", props);

        Field emfField = JpaUtil.class.getDeclaredField("emf");
        emfField.setAccessible(true);
        emfField.set(null, testEmf);
    }

    @AfterAll
    static void closeH2() throws Exception {
        Field emfField = JpaUtil.class.getDeclaredField("emf");
        emfField.setAccessible(true);
        emfField.set(null, null);
        if (testEmf != null && testEmf.isOpen()) {
            testEmf.close();
        }
    }

    private Long seedTechnician(BigDecimal initialBalance) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        String uid = String.valueOf(System.nanoTime());
        try {
            tx.begin();
            Technician tech = new Technician(
                    "T" + uid.substring(uid.length() - 10),
                    "Thợ thử nghiệm",
                    "0912888333",
                    new Location("Quận 3", 10.78, 106.69)
            );
            if (initialBalance != null) {
                Wallet wallet = new Wallet(tech);
                wallet.setBalance(initialBalance);
            }
            em.persist(tech);
            tx.commit();
            return tech.getUserId();
        } finally {
            em.close();
        }
    }

    // thợ chưa có ví thì findOrCreateByTechnicianId tự tạo ví số dư 0 đ (BR10)
    @Test
    void testFindOrCreateWalletDefaultsToZero() {
        Long techId = seedTechnician(null);
        Wallet wallet = walletDAO.findOrCreateByTechnicianId(techId);
        assertNotNull(wallet.getWalletId());
        assertEquals(0, BigDecimal.ZERO.compareTo(wallet.getBalance()));
    }

    // rút tiền hợp lệ (0 < số tiền <= số dư, kể cả số dư nhỏ 5.000 đ) và chặn rút vượt số dư hoặc <= 0
    @Test
    void testWithdrawValidAndInvalidAmounts() {
        Long techId = seedTechnician(new BigDecimal("505000"));

        Wallet afterFirst = walletDAO.withdraw(techId, new BigDecimal("500000"));
        assertEquals(0, new BigDecimal("5000").compareTo(afterFirst.getBalance()));

        assertThrows(IllegalStateException.class,
                () -> walletDAO.withdraw(techId, new BigDecimal("10000")));
        assertThrows(IllegalArgumentException.class,
                () -> walletDAO.withdraw(techId, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> walletDAO.withdraw(techId, new BigDecimal("-5000")));

        // rút nốt 5.000 đ còn lại thành công
        Wallet afterAll = walletDAO.withdraw(techId, new BigDecimal("5000"));
        assertEquals(0, BigDecimal.ZERO.compareTo(afterAll.getBalance()));
    }

    // ví có 500.000 đ, hai luồng cùng rút 400.000 đ đồng thời -> chỉ một luồng thành công, còn 100.000 đ
    @Test
    void testConcurrentWithdrawPreventsOverdraft() throws InterruptedException {
        Long techId = seedTechnician(new BigDecimal("500000"));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);

        for (int i = 0; i < 2; i++) {
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    walletDAO.withdraw(techId, new BigDecimal("400000"));
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    failCount.incrementAndGet();
                }
            });
        }

        ready.await();
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));

        assertEquals(1, successCount.get());
        assertEquals(1, failCount.get());
        Wallet reloaded = walletDAO.findByTechnicianId(techId);
        assertEquals(0, new BigDecimal("100000").compareTo(reloaded.getBalance()));
    }

    // ví có 500.000 đ, vừa rút 400.000 đ vừa cộng 255.000 đ đồng thời qua lockAndRefresh -> số dư chuẩn 355.000 đ
    @Test
    void testConcurrentWithdrawAndCreditPreservesExactBalance() throws InterruptedException {
        Long techId = seedTechnician(new BigDecimal("500000"));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        pool.submit(() -> {
            ready.countDown();
            try {
                start.await();
                walletDAO.withdraw(techId, new BigDecimal("400000"));
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        });

        pool.submit(() -> {
            EntityManager em = JpaUtil.getEntityManager();
            EntityTransaction tx = em.getTransaction();
            try {
                // tải trước đối tượng ví vào persistence context để mô phỏng dữ liệu cũ trong bộ nhớ
                walletDAO.findByTechnicianId(techId);
                em.find(Technician.class, techId).getWallet();
                ready.countDown();
                start.await();

                tx.begin();
                Wallet locked = walletDAO.lockAndRefresh(em, techId);
                locked.addFunds(new BigDecimal("255000"));
                tx.commit();
            } catch (Exception e) {
                if (tx.isActive()) tx.rollback();
                throw new RuntimeException(e);
            } finally {
                em.close();
            }
        });

        ready.await();
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));

        Wallet reloaded = walletDAO.findByTechnicianId(techId);
        assertEquals(0, new BigDecimal("355000").compareTo(reloaded.getBalance()));
    }

    // kiểm tra đọc số tiền rút trong WalletServlet: nhận số dương tối đa 2 chữ số thập phân, chặn âm/quá giới hạn
    @Test
    void testParseAmountValidation() {
        assertEquals(0, new BigDecimal("150000").compareTo(WalletServlet.parseAmount("150000.00")));
        assertEquals(0, new BigDecimal("5000.5").compareTo(WalletServlet.parseAmount(" 5000.5 ")));
        assertNull(WalletServlet.parseAmount("0"));
        assertNull(WalletServlet.parseAmount("-10000"));
        assertNull(WalletServlet.parseAmount("100.123"));
        assertNull(WalletServlet.parseAmount("99999999999999"));
        assertNull(WalletServlet.parseAmount("abc"));
    }
}
