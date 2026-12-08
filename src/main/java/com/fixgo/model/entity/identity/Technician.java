package com.fixgo.model.entity.identity;

import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.enumeration.AvailabilityStatus;
import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "technicians")
@PrimaryKeyJoinColumn(name = "user_id")
public class Technician extends User {
    @Column(name = "address")
    private String address;

    @Enumerated(EnumType.STRING)
    @Column(name = "availability_status", nullable = false)
    private AvailabilityStatus availabilityStatus = AvailabilityStatus.UNAVAILABLE;

    // hồ sơ chuyên môn của thợ
    @OneToMany(mappedBy = "technician", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<QualificationProfile> qualificationProfiles = new ArrayList<>();

    // ví của thợ
    @OneToOne(mappedBy = "technician", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Wallet wallet;

    public Technician() {
    }

    public Technician(String nationalId, String fullName, String phoneNumber, String address) {
        super(nationalId, fullName, phoneNumber);
        setAddress(address);
    }

    public Technician(String nationalId, String fullName, String phoneNumber,
                      String address, List<QualificationProfile> qualificationProfiles) {
        this(nationalId, fullName, phoneNumber, address);
        if (qualificationProfiles != null) {
            for (QualificationProfile profile : qualificationProfiles) {
                addQualificationProfile(profile);
            }
        }
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        if (address == null || address.isBlank()) {
            throw new IllegalArgumentException("Dia chi tho khong duoc rong");
        }
        this.address = address;
    }

    public AvailabilityStatus getAvailabilityStatus() {
        return availabilityStatus;
    }

    public void setAvailabilityStatus(AvailabilityStatus availabilityStatus) {
        if (availabilityStatus == null) {
            throw new IllegalArgumentException("Trang thai san sang khong duoc null");
        }
        this.availabilityStatus = availabilityStatus;
    }

    public List<QualificationProfile> getQualificationProfiles() {
        return qualificationProfiles;
    }

    public void addQualificationProfile(QualificationProfile profile) {
        if (profile == null) {
            throw new IllegalArgumentException("Ho so khong duoc null");
        }
        profile.setTechnician(this);
    }

    public void removeQualificationProfile(QualificationProfile profile) {
        if (qualificationProfiles.contains(profile)) {
            profile.setTechnician(null);
        }
    }

    public Wallet getWallet() {
        return wallet;
    }

    public void setWallet(Wallet wallet) {
        if (wallet == null) {
            throw new IllegalArgumentException("Vi khong duoc null");
        }
        if (this.wallet != null && this.wallet != wallet) {
            throw new IllegalStateException("Tho da co vi");
        }
        if (wallet.getTechnician() != null && wallet.getTechnician() != this) {
            throw new IllegalStateException("Vi da thuoc tho khac");
        }
        this.wallet = wallet;
        if (wallet.getTechnician() != this) {
            wallet.setTechnician(this);
        }
    }

    public void updateStatus(AvailabilityStatus status) {
        setAvailabilityStatus(status);
    }

    @PrePersist
    @PreUpdate
    private void validate() {
        setAddress(address);
        setAvailabilityStatus(availabilityStatus);
    }
}
