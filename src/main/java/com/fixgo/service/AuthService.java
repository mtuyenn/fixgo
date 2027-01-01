package com.fixgo.service;

import com.fixgo.model.dao.AccountDAO;
import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.identity.*;
import com.fixgo.model.enumeration.*;
import com.fixgo.util.FormUtil;
import com.fixgo.util.PasswordUtil;

import java.util.Locale;

public class AuthService {

    private final AccountDAO accountDAO = new AccountDAO();

    // kiểm tra toàn bộ dữ liệu form đăng ký; trả về câu báo lỗi hoặc null nếu hợp lệ
    public String validateRegistration(String fullName, String phone, String nationalId,
                                       String email, String password, String confirmPassword) {
        if (fullName == null || fullName.isBlank()
                || phone == null || phone.isBlank()
                || email == null || email.isBlank()
                || password == null || password.isBlank()) {
            return "Vui lòng nhập đầy đủ họ tên, số điện thoại, email và mật khẩu.";
        }

        String error = FormUtil.contactError(phone, nationalId);
        if (error != null) return error;
        if (password.length() < 6 || !password.equals(confirmPassword)) {
            return "Mật khẩu phải từ 6 ký tự và khớp với ô nhập lại.";
        }

        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);
        if (accountDAO.existsByEmail(cleanEmail)) {
            return "Email này đã được đăng ký. Vui lòng đăng nhập để tiếp tục.";
        }

        if (accountDAO.existsByNationalId(nationalId == null ? null : nationalId.trim(), null)) {
            return "Số CCCD này đã được đăng ký ở tài khoản khác.";
        }

        return null;
    }

    // tạo mới Account ở trạng thái PENDING_VERIFICATION kèm Customer hoặc Technician (+ Wallet)
    public Account createPendingAccount(String roleParam, String nationalId, String fullName,
                                        String phone, String email, String rawPassword) {
        String cleanNationalId = (nationalId == null || nationalId.isBlank()) ? null : nationalId.trim();
        String cleanName = fullName.trim();
        String cleanPhone = phone.trim();
        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);

        Role accountRole;
        User user;
        if (roleParam != null && roleParam.equals("TECHNICIAN")) {
            accountRole = Role.TECHNICIAN;
            Technician technician = new Technician(cleanNationalId, cleanName, cleanPhone, null);
            new Wallet(technician);
            user = technician;
        } else {
            accountRole = Role.CUSTOMER;
            user = new Customer(cleanNationalId, cleanName, cleanPhone);
        }

        String passwordHash = PasswordUtil.hashAndSaltPassword(rawPassword);
        Account account = new Account(cleanEmail, passwordHash, accountRole, user);
        accountDAO.save(account);
        return account;
    }
}
