package com.fixgo.model.entity.identity;

import com.fixgo.model.enumeration.ApprovalStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "admins")
@PrimaryKeyJoinColumn(name = "user_id")
public class Admin extends User {

    public Admin() {
    }

    public Admin(String nationalId, String fullName, String phoneNumber) {
        super(nationalId, fullName, phoneNumber);
    }

    public void approveProfile(QualificationProfile profile, ApprovalStatus status) {
        if (profile == null || status == null) {
            throw new IllegalArgumentException("Ho so va trang thai khong duoc null");
        }
        profile.setApprovalStatus(status);
        profile.setApprovedBy(this);
    }
}
