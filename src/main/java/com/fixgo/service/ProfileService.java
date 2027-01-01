package com.fixgo.service;

import com.fixgo.util.FormUtil;
import com.fixgo.model.dao.AccountDAO;
import com.fixgo.model.dao.CustomerDAO;
import com.fixgo.model.dao.QualificationProfileDAO;
import com.fixgo.model.dao.ServiceCategoryDAO;
import com.fixgo.model.dao.TechnicianDAO;
import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.*;
import com.fixgo.model.enumeration.*;
import com.fixgo.util.PasswordUtil;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class ProfileService {

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            ".jpg", ".jpeg", ".png", ".webp", ".pdf", ".doc", ".docx"
    );
    private static final Path UPLOAD_DIR = Paths.get(
            System.getProperty("user.home"), "fixgo_uploads", "certificates"
    );

    private final AccountDAO accountDAO = new AccountDAO();
    private final CustomerDAO customerDAO = new CustomerDAO();
    private final TechnicianDAO technicianDAO = new TechnicianDAO();
    private final QualificationProfileDAO profileDAO = new QualificationProfileDAO();
    private final ServiceCategoryDAO categoryDAO = new ServiceCategoryDAO();

    // AuthFilter đã nạp thợ và ví trong cùng truy vấn.
    public BigDecimal getWalletBalance(Technician technician) {
        Wallet wallet = technician.getWallet();
        if (wallet == null || wallet.getBalance() == null) {
            return BigDecimal.ZERO;
        }
        return wallet.getBalance();
    }

    // lấy chữ cái đầu của tên gọi (ví dụ "Nguyễn Thu Lan" -> "L") cho hình đại diện tròn
    public String extractInitial(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "U";
        }
        String clean = fullName.trim();
        int start = clean.lastIndexOf(' ') + 1;
        return clean.substring(start, start + 1).toUpperCase();
    }

    // kiểm tra thợ đã có ít nhất một hồ sơ chuyên môn được duyệt (APPROVED) chưa
    public boolean hasApprovedProfile(List<QualificationProfile> profiles) {
        if (profiles == null) {
            return false;
        }
        for (QualificationProfile p : profiles) {
            if (p.getApprovalStatus() == ApprovalStatus.APPROVED) {
                return true;
            }
        }
        return false;
    }

    // tạo thông báo nhắc thợ hoàn tất hồ sơ / chờ duyệt trước khi nhận đơn (trả về null khi đã đủ điều kiện)
    public String getOnboardingNotice(List<QualificationProfile> profiles) {
        if (profiles == null || profiles.isEmpty()) {
            return "Bạn cần tải lên chứng chỉ ở tab Hồ sơ chuyên môn để quản trị viên duyệt trước khi nhận đơn.";
        }

        if (hasApprovedProfile(profiles)) return null;
        for (QualificationProfile p : profiles) {
            if (p.getApprovalStatus() == ApprovalStatus.PENDING_APPROVAL) {
                return "Hồ sơ chuyên môn của bạn đang chờ quản trị viên duyệt. Sau khi được duyệt, các chức năng nhận đơn sẽ tự động mở khóa.";
            }
        }
        return "Hồ sơ chuyên môn của bạn đã bị từ chối. Vui lòng tải lên lại file chứng chỉ mới ở tab Hồ sơ chuyên môn.";
    }

    // 1. Cập nhật họ tên, số điện thoại (đúng 10 số), CCCD (đúng 12 số)
    public String updatePersonalInfo(Account account, String fullName, String phone, String nationalId) {
        if (fullName == null || fullName.isBlank() || phone == null || phone.isBlank()) {
            return "Họ tên và số điện thoại không được để trống.";
        }

        String error = FormUtil.contactError(phone, nationalId);
        if (error != null) return error;
        String cleanNationalId = nationalId == null || nationalId.isBlank() ? null : nationalId.trim();
        Long userId = account.getUser().getUserId();
        if (accountDAO.existsByNationalId(cleanNationalId, userId)) {
            return "Số CCCD này đã được đăng ký ở tài khoản khác.";
        }

        if (account.getUser() instanceof Customer || account.getUser() instanceof Technician) {
            accountDAO.updateProfile(userId, fullName.trim(), phone.trim(), cleanNationalId);
        }
        return null;
    }

    // 2. Đổi mật khẩu
    public String changePassword(Account account, String oldPass, String newPass, String confirmPass) {
        if (!PasswordUtil.checkPassword(oldPass, account.getPasswordHash())) {
            return "Mật khẩu hiện tại chưa đúng.";
        }
        if (newPass == null || newPass.length() < 6 || !newPass.equals(confirmPass)) {
            return "Mật khẩu mới phải từ 6 ký tự và khớp với ô nhập lại.";
        }

        account.changePassword(PasswordUtil.hashAndSaltPassword(newPass));
        accountDAO.update(account);
        return null;
    }

    public String changeAddress(Long userId, String address, String lat, String lng, boolean delete) {
        if (!delete && (address == null || address.isBlank())) return "Vui lòng nhập địa chỉ cụ thể.";
        Location input = FormUtil.location(address, lat, lng);
        if (input == null) {
            return delete ? "Địa chỉ không còn trong danh sách." : "Vị trí không hợp lệ. Vui lòng ghim lại trên bản đồ.";
        }
        Customer customer = customerDAO.findByIdWithAddresses(userId);
        List<Location> addresses = customer.getAddresses();
        Location saved = customer.findAddress(input);
        if (delete) {
            if (saved == null) return "Địa chỉ không còn trong danh sách.";
            addresses.remove(saved);
        } else {
            if (saved != null) return "Địa chỉ này đã có trong danh sách đã lưu.";
            addresses.add(input);
        }
        customerDAO.update(customer);
        return null;
    }

    // 4. Thợ nộp hoặc cập nhật hồ sơ chuyên môn kèm file chứng chỉ (BR02)
    public String submitQualification(Long userId, String categoryIdStr, String yearsStr, Part filePart) {
        Long categoryId = FormUtil.positiveId(categoryIdStr);
        if (categoryId == null) {
            return "Vui lòng chọn nhóm dịch vụ hợp lệ.";
        }

        ServiceCategory category = categoryDAO.findById(categoryId);
        if (category == null) {
            return "Nhóm dịch vụ đã chọn không còn tồn tại.";
        }

        int years;
        try {
            years = Integer.parseInt(yearsStr == null ? "" : yearsStr.trim());
            if (years < 0 || years > 50) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            return "Số năm kinh nghiệm phải từ 0 đến 50 năm.";
        }

        if (filePart == null || filePart.getSize() <= 0) {
            return "Vui lòng chọn file chứng chỉ để tải lên.";
        }
        if (filePart.getSize() > MAX_FILE_SIZE) {
            return "File chứng chỉ không được vượt quá 5MB.";
        }

        String extension = extractValidExtension(filePart.getSubmittedFileName());
        if (extension == null) {
            return "Định dạng file không hỗ trợ. Chỉ nhận ảnh (JPG, PNG, WEBP) hoặc tài liệu (PDF, DOC, DOCX).";
        }

        // kiểm tra hồ sơ cũ của nhóm dịch vụ này trước khi lưu file lên ổ đĩa
        QualificationProfile existing = null;
        for (QualificationProfile p : profileDAO.findByTechnicianId(userId)) {
            if (p.getServiceCategory().getCategoryId().equals(categoryId)) {
                existing = p;
                break;
            }
        }
        if (existing != null && existing.getApprovalStatus() == ApprovalStatus.APPROVED) {
            return "Hồ sơ nhóm dịch vụ này đã được duyệt.";
        }

        String savedCertificatePath;
        try {
            savedCertificatePath = saveUploadedCertificate(userId, categoryId, extension, filePart);
        } catch (IOException e) {
            return "Không thể lưu file chứng chỉ lúc này. Vui lòng thử lại.";
        }

        String oldCertificatePath = (existing != null) ? existing.getCertificate() : null;
        try {
            if (existing == null) {
                Technician techRef = new Technician();
                techRef.setUserId(userId);
                profileDAO.save(new QualificationProfile(techRef, category, savedCertificatePath, years));
            } else {
                if (!profileDAO.replaceCertificateIfUnchanged(existing.getProfileId(), userId,
                        oldCertificatePath, savedCertificatePath, years)) {
                    deleteCertificateFile(savedCertificatePath);
                    return "Hồ sơ đã thay đổi hoặc được duyệt. Vui lòng tải lại trang.";
                }
            }
        } catch (RuntimeException e) {
            // nếu lưu CSDL thất bại thì xóa file mới vừa ghi, giữ nguyên file cũ
            deleteCertificateFile(savedCertificatePath);
            throw e;
        }

        // chỉ xóa file chứng chỉ cũ sau khi CSDL đã cập nhật thành công
        if (oldCertificatePath != null && !oldCertificatePath.equals(savedCertificatePath)) {
            deleteCertificateFile(oldCertificatePath);
        }
        return null;
    }

    // kiểm tra quyền xem file chứng chỉ: chỉ cho phép Admin hoặc chính kỹ thuật viên sở hữu hồ sơ
    private boolean validCertificatePath(String pathInfo) {
        if (pathInfo == null || !pathInfo.startsWith("/") || pathInfo.length() < 2) return false;
        String name = pathInfo.substring(1);
        return !name.contains("..") && !name.contains("/") && !name.contains("\\") && !name.contains(":");
    }

    public boolean canViewCertificate(Account viewer, String pathInfo) {
        if (viewer == null || !validCertificatePath(pathInfo)) return false;
        String fileName = pathInfo.substring(1);
        if (viewer.getRole() == Role.ADMIN) {
            return true;
        }
        if (viewer.getRole() != Role.TECHNICIAN || viewer.getUser() == null) {
            return false;
        }
        QualificationProfile profile = profileDAO.findByCertificate("/uploads/certificates/" + fileName);
        return profile != null
                && profile.getTechnician() != null
                && profile.getTechnician().getUserId().equals(viewer.getUser().getUserId());
    }

    // lấy đường dẫn file chứng chỉ trên ổ đĩa để hiển thị ra trình duyệt
    public Path getCertificateFilePath(String pathInfo) {
        if (!validCertificatePath(pathInfo)) return null;
        String fileName = pathInfo.substring(1);
        Path target = UPLOAD_DIR.resolve(fileName).normalize();
        if (!target.startsWith(UPLOAD_DIR) || !Files.isRegularFile(target)) {
            return null;
        }
        return target;
    }

    // 5. Thợ lưu vị trí cơ sở
    public String updateBaseLocation(Long userId, String address, String latStr, String lngStr) {
        if (address == null || address.isBlank()) {
            return "Vui lòng nhập địa chỉ cơ sở.";
        }

        Location location = FormUtil.location(address, latStr, lngStr);
        if (location == null) return "Vị trí không hợp lệ. Vui lòng ghim lại trên bản đồ.";
        Technician tech = technicianDAO.findById(userId);
        tech.setBaseLocation(location);
        technicianDAO.update(tech);
        return null;
    }

    // Có tọa độ GPS thì bắt đầu nhận đơn, null thì chuyển sang nghỉ.
    public String setAvailability(Long userId, Location currentLocation) {
        synchronized (ProfileService.class) {
            Technician tech = technicianDAO.findById(userId);
            if (tech == null) {
                return "Không tìm thấy hồ sơ thợ.";
            }
            if (currentLocation != null && !hasApprovedProfile(profileDAO.findByTechnicianId(userId))) {
                return "Bạn cần có ít nhất một hồ sơ chuyên môn được quản trị viên duyệt trước khi bật Sẵn sàng.";
            }
            tech.updateStatus(currentLocation == null ? AvailabilityStatus.UNAVAILABLE : AvailabilityStatus.AVAILABLE);
            technicianDAO.update(tech);
            DispatchService.setCurrentLocation(userId, currentLocation);
            return null;
        }
    }

    private String extractValidExtension(String submittedName) {
        if (submittedName == null) {
            return null;
        }
        int dotIndex = submittedName.lastIndexOf('.');
        if (dotIndex < 0) {
            return null;
        }
        String ext = submittedName.substring(dotIndex).toLowerCase();
        return ALLOWED_EXTENSIONS.contains(ext) ? ext : null;
    }

    private String saveUploadedCertificate(Long userId, Long categoryId, String ext, Part filePart)
            throws IOException {
        Files.createDirectories(UPLOAD_DIR);
        String fileName = "cert_" + userId + "_" + categoryId + "_"
                + UUID.randomUUID().toString().substring(0, 8) + ext;
        Path target = UPLOAD_DIR.resolve(fileName);
        try (InputStream in = filePart.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return "/uploads/certificates/" + fileName;
    }

    private void deleteCertificateFile(String certPath) {
        if (certPath == null || !certPath.startsWith("/uploads/certificates/")) {
            return;
        }
        String fileName = certPath.substring("/uploads/certificates/".length());
        Path target = UPLOAD_DIR.resolve(fileName).normalize();
        if (target.startsWith(UPLOAD_DIR)) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
            }
        }
    }
}
