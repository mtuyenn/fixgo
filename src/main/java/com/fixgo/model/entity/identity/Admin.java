package com.fixgo.model.entity.identity;

import com.fixgo.model.entity.order.WarrantyRequest;
import com.fixgo.model.enumeration.ApprovalStatus;
import com.fixgo.model.enumeration.WarrantyStatus;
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
    }

    public void processWarranty(WarrantyRequest warrantyRequest, WarrantyStatus status, String resolutionResult) {
        if (warrantyRequest == null || status == null) {
            throw new IllegalArgumentException("Yeu cau bao hanh va trang thai khong duoc null");
        }
        warrantyRequest.setStatus(status);
        warrantyRequest.setResolutionResult(resolutionResult);
    }
}
