package com.fixgo.model;

import com.fixgo.model.dao.QualificationProfileDAO;
import com.fixgo.model.dto.PendingProfileDTO;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.identity.QualificationProfile;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.enumeration.ApprovalStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PendingProfileDTOTest extends DatabaseTest {
    @Test
    void returnsPendingProfilesWithMatchingEmailsAndKeepsProfilesWithoutAccounts() {
        Long profileId;
        Long noAccountId;
        try (EntityManager em = JpaUtil.getEntityManager()) {
            em.getTransaction().begin();
            ServiceCategory category = new ServiceCategory("Điện lạnh", "");
            em.persist(category);
            Technician technician = new Technician(null, "Thợ kiểm thử", null, null);
            em.persist(technician);
            Account account = new Account("tho@example.invalid", "hash", Role.TECHNICIAN, technician);
            em.persist(account);
            QualificationProfile profile = new QualificationProfile(technician, category, "chứng chỉ", 3);
            em.persist(profile);
            Technician noAccount = new Technician(null, "Thợ chưa có tài khoản", null, null);
            em.persist(noAccount);
            QualificationProfile second = new QualificationProfile(noAccount, category, "chứng chỉ khác", 1);
            em.persist(second);
            Technician approved = new Technician(null, "Thợ đã duyệt", null, null);
            em.persist(approved);
            QualificationProfile completed = new QualificationProfile(approved, category, "đã duyệt", 2);
            completed.setApprovalStatus(ApprovalStatus.APPROVED);
            em.persist(completed);
            em.getTransaction().commit();
            profileId = profile.getProfileId();
            noAccountId = second.getProfileId();
        }

        List<PendingProfileDTO> rows = new QualificationProfileDAO().findPendingProfiles();
        assertEquals(2, rows.size());
        PendingProfileDTO first = rows.stream().filter(row -> row.getProfileId().equals(profileId)).findFirst().orElseThrow();
        assertEquals("Thợ kiểm thử", first.getFullName());
        assertEquals("tho@example.invalid", first.getEmail());
        assertEquals("Điện lạnh", first.getCategoryName());
        assertEquals(3, first.getExperienceYears());
        assertEquals("chứng chỉ", first.getCertificate());
        assertNull(rows.stream().filter(row -> row.getProfileId().equals(noAccountId)).findFirst().orElseThrow().getEmail());
    }
}
