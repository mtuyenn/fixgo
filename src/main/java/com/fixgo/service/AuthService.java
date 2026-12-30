package com.fixgo.service;

import com.fixgo.model.dao.AccountDAO;
import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.identity.*;
import com.fixgo.model.enumeration.*;
import com.fixgo.util.MailUtil;
import com.fixgo.util.PasswordUtil;
import jakarta.mail.MessagingException;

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

        if (!phone.trim().matches("[0-9]{10}")) {
            return "Số điện thoại phải gồm đúng 10 chữ số.";
        }

        String cleanNationalId = (nationalId == null || nationalId.isBlank()) ? null : nationalId.trim();
        if (cleanNationalId != null && !cleanNationalId.matches("[0-9]{12}")) {
            return "Số CCCD phải gồm đúng 12 chữ số.";
        }

        if (password.length() < 6 || !password.equals(confirmPassword)) {
            return "Mật khẩu phải từ 6 ký tự và khớp với ô nhập lại.";
        }

        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);
        if (accountDAO.existsByEmail(cleanEmail)) {
            return "Email này đã được đăng ký. Vui lòng đăng nhập để tiếp tục.";
        }

        if (accountDAO.existsByNationalId(cleanNationalId, null)) {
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

    // lấy tài khoản đang chờ xác minh theo ID; trả về null nếu không tồn tại hoặc đã đổi trạng thái
    public Account getPendingAccount(Long accountId) {
        if (accountId == null) {
            return null;
        }
        Account account = accountDAO.findById(accountId);
        if (account == null || account.getStatus() != AccountStatus.PENDING_VERIFICATION) {
            return null;
        }
        return account;
    }

    // sinh mã OTP 6 số và gửi email
    public String sendNewOtp(String toEmail) throws MessagingException {
        String code = MailUtil.generateCode();
        MailUtil.sendVerificationEmail(toEmail, code);
        return code;
    }

    // kích hoạt tài khoản sang ACTIVE và xóa bộ đếm giới hạn gửi thư
    public void activateAccount(Long accountId) {
        accountDAO.activatePendingAccount(accountId);
        MailUtil.clearTracking(accountId);
    }
}
