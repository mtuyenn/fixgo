package com.fixgo.model.entity.identity;

import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.enumeration.ApprovalStatus;
import jakarta.persistence.*;

@Entity
@Table(name = "qualification_profiles", uniqueConstraints = @UniqueConstraint(
        name = "uq_qualification_technician_category", columnNames = {"technician_id", "category_id"}))
public class QualificationProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "profile_id")
    private Long profileId;

    // giấy chứng nhận chuyên môn
    @Column(name = "certificate", nullable = false, length = 1000)
    private String certificate;

    // kinh nghiệm
    @Column(name = "experience_years")
    private int experienceYears;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false)
    private ApprovalStatus approvalStatus = ApprovalStatus.PENDING_APPROVAL;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "technician_id", nullable = false)
    private Technician technician;

    // loại dịch vụ
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private ServiceCategory serviceCategory;

    // admin đã duyệt / từ chối hồ sơ (null khi hồ sơ còn chờ duyệt)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by")
    private Admin approvedBy;

    public QualificationProfile() {
    }

    public QualificationProfile(Technician technician, ServiceCategory serviceCategory,
                                String certificate, int experienceYears) {
        this.certificate = certificate;
        setExperienceYears(experienceYears);
        this.serviceCategory = serviceCategory;
        if (technician == null) {
            throw new IllegalArgumentException("Tho khong duoc null");
        }
        setTechnician(technician);
    }

    public Long getProfileId() {
        return profileId;
    }

    public void setProfileId(Long profileId) {
        this.profileId = profileId;
    }

    public String getCertificate() {
        return certificate;
    }

    public void setCertificate(String certificate) {
        this.certificate = certificate;
    }

    public int getExperienceYears() {
        return experienceYears;
    }

    public void setExperienceYears(int experienceYears) {
        if (experienceYears < 0) {
            throw new IllegalArgumentException("So nam kinh nghiem khong duoc am");
        }
        this.experienceYears = experienceYears;
    }

    public ApprovalStatus getApprovalStatus() {
        return approvalStatus;
    }

    public void setApprovalStatus(ApprovalStatus approvalStatus) {
        if (approvalStatus == null) {
            throw new IllegalArgumentException("Trang thai duyet khong duoc null");
        }
        this.approvalStatus = approvalStatus;
    }

    public Technician getTechnician() {
        return technician;
    }

    public void setTechnician(Technician technician) {
        if (this.technician == technician) {
            return;
        }
        if (this.technician != null && technician != null && this.technician != technician) {
            throw new IllegalStateException("Ho so da thuoc tho khac");
        }
        if (this.technician != null) {
            this.technician.getQualificationProfiles().remove(this);
        }
        this.technician = technician;
        if (technician != null && !technician.getQualificationProfiles().contains(this)) {
            technician.getQualificationProfiles().add(this);
        }
    }

    public ServiceCategory getServiceCategory() {
        return serviceCategory;
    }

    public void setServiceCategory(ServiceCategory serviceCategory) {
        this.serviceCategory = serviceCategory;
    }

    public Admin getApprovedBy() {
        return approvedBy;
    }

    public void setApprovedBy(Admin approvedBy) {
        this.approvedBy = approvedBy;
    }

    @PrePersist
    @PreUpdate
    private void validate() {
        setExperienceYears(experienceYears);
        setApprovalStatus(approvalStatus);
    }
}
