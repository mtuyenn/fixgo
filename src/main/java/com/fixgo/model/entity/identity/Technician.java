package com.fixgo.model.entity.identity;

import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.enumeration.AvailabilityStatus;
import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "technicians")
@PrimaryKeyJoinColumn(name = "user_id")
public class Technician extends User {
    // vị trí cơ sở của thợ, dùng để tính khoảng cách khi điều phối đơn
    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "address", column = @Column(name = "base_address")),
            @AttributeOverride(name = "latitude", column = @Column(name = "base_latitude")),
            @AttributeOverride(name = "longitude", column = @Column(name = "base_longitude"))
    })
    private Location baseLocation;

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

    public Technician(String nationalId, String fullName, String phoneNumber, Location baseLocation) {
        super(nationalId, fullName, phoneNumber);
        this.baseLocation = baseLocation;
    }

    public Technician(String nationalId, String fullName, String phoneNumber,
                      Location baseLocation, List<QualificationProfile> qualificationProfiles) {
        this(nationalId, fullName, phoneNumber, baseLocation);
        if (qualificationProfiles != null) {
            for (QualificationProfile profile : qualificationProfiles) {
                addQualificationProfile(profile);
            }
        }
    }

    public Location getBaseLocation() {
        return baseLocation;
    }

    public void setBaseLocation(Location baseLocation) {
        this.baseLocation = baseLocation;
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
        setAvailabilityStatus(availabilityStatus);
    }
}
