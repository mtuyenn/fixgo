package com.fixgo.model;

import com.fixgo.model.dao.AccountDAO;
import com.fixgo.model.dao.AdminDAO;
import com.fixgo.model.dao.QualificationProfileDAO;
import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.*;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;
import com.fixgo.model.enumeration.*;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.*;
import org.junit.jupiter.api.*;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class AdminDAOTest {
    private static EntityManagerFactory factory;
    private static Field factoryField;
    private static Object originalFactory;

    @BeforeAll
    static void setup() throws Exception {
        factory = Persistence.createEntityManagerFactory("fixgoPU", Map.of(
                "jakarta.persistence.jdbc.driver", "org.h2.Driver",
                "jakarta.persistence.jdbc.url", "jdbc:h2:mem:admin_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
                "jakarta.persistence.jdbc.user", "sa", "jakarta.persistence.jdbc.password", "",
                "hibernate.hbm2ddl.auto", "create-drop", "hibernate.show_sql", "false"));
        factoryField = JpaUtil.class.getDeclaredField("emf");
        factoryField.setAccessible(true);
        originalFactory = factoryField.get(null);
        factoryField.set(null, factory);
    }

    @AfterAll
    static void cleanup() throws Exception {
        factoryField.set(null, originalFactory);
        factory.close();
    }

    @Test
    void staleCertificateCannotBeApprovedAndApprovedProfileCannotBeOverwritten() {
        EntityManager em = factory.createEntityManager();
        em.getTransaction().begin();
        ServiceCategory category = new ServiceCategory("Nhom", "");
        em.persist(category);
        Technician technician = new Technician(null, "Tho", null, null);
        em.persist(technician);
        QualificationProfile profile = new QualificationProfile(technician, category, "ban-A", 2);
        em.persist(profile);
        Account account = new Account("admin-test@example.invalid", "hash", Role.ADMIN, new Admin(null, "Admin", null));
        account.setStatus(AccountStatus.ACTIVE);
        em.persist(account);
        em.getTransaction().commit();
        Long profileId = profile.getProfileId(), userId = technician.getUserId(), accountId = account.getAccountId();
        em.close();

        QualificationProfileDAO profiles = new QualificationProfileDAO();
        assertTrue(profiles.replaceCertificateIfUnchanged(profileId, userId, "ban-A", "ban-B", 3));
        AdminDAO admin = new AdminDAO();
        assertFalse(admin.updateProfileStatus(profileId, accountId, ApprovalStatus.APPROVED, "ban-A", 2));
        assertTrue(admin.updateProfileStatus(profileId, accountId, ApprovalStatus.APPROVED, "ban-B", 3));
        assertFalse(profiles.replaceCertificateIfUnchanged(profileId, userId, "ban-B", "ban-C", 4));
        EntityManager verify = factory.createEntityManager();
        assertEquals(ApprovalStatus.APPROVED, verify.find(QualificationProfile.class, profileId).getApprovalStatus());
        verify.close();
    }

    @Test
    void serviceInOrderCannotBeDeleted() {
        EntityManager em = factory.createEntityManager();
        em.getTransaction().begin();
        ServiceCategory category = new ServiceCategory("Nhom co don", "");
        Service service = new Service("Dich vu", BigDecimal.TEN, 30, category);
        em.persist(category);
        Customer customer = new Customer(null, "Khach", null);
        em.persist(customer);
        ServiceOrder order = new ServiceOrder(customer, new Location("Dia chi", 10.7, 106.7), BookingType.INSTANT_BOOKING, null, "");
        new ServiceOrderDetail(order, service, BigDecimal.TEN, 1);
        em.persist(order);
        em.getTransaction().commit();
        Long serviceId = service.getServiceId();
        em.close();
        assertEquals(AdminDAO.CatalogStatus.SERVICE_IN_USE,
                new AdminDAO().updateCatalog("deleteService", serviceId, null).status());
        EntityManager verify = factory.createEntityManager();
        assertNotNull(verify.find(Service.class, serviceId));
        verify.close();
    }

    @Test
    void accountSearchTreatsWildcardsAsText() {
        AccountDAO dao = new AccountDAO();
        Account account = new Account("search-test@example.invalid", "hash", Role.CUSTOMER, new Customer(null, "Khach tim kiem", null));
        account.setStatus(AccountStatus.ACTIVE);
        dao.save(account);
        assertTrue(dao.search("search-test@", Role.CUSTOMER).stream().anyMatch(a -> a.getEmail().equals("search-test@example.invalid")));
        assertTrue(dao.search("%", null).isEmpty());
    }
}
