package com.fixgo.service;

import com.fixgo.model.dao.*;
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
    private final WalletDAO walletDAO = new WalletDAO();

    // lấy tài khoản mới nhất từ DB và đảm bảo còn đang ACTIVE
    public Account getActiveAccount(String email) {
        if (email == null) {
            return null;
        }
        Account account = accountDAO.findByEmail(email);
        if (account == null || account.getStatus() != AccountStatus.ACTIVE) {
            return null;
        }
        return account;
    }

    public Customer getCustomerWithAddresses(Long userId) {
        return customerDAO.findByIdWithAddresses(userId);
    }

    public Technician getTechnician(Long userId) {
        return technicianDAO.findById(userId);
    }

    public List<QualificationProfile> getQualifications(Long userId) {
        return profileDAO.findByTechnicianId(userId);
    }

    public List<ServiceCategory> getAllCategories() {
        return categoryDAO.findAll();
    }

    // lấy số dư ví hiện tại của thợ để hiển thị trên thanh đầu trang
    public BigDecimal getWalletBalance(Long technicianId) {
        Wallet wallet = walletDAO.findByTechnicianId(technicianId);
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
        int lastSpace = clean.lastIndexOf(' ');
        String firstChar = (lastSpace >= 0 && lastSpace + 1 < clean.length())
                ? clean.substring(lastSpace + 1, lastSpace + 2)
                : clean.substring(0, 1);
        return firstChar.toUpperCase();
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
    public String getOnboardingNotice(Technician technician, List<QualificationProfile> profiles) {
        if (profiles == null || profiles.isEmpty()) {
            return "Bạn cần tải lên chứng chỉ ở tab Hồ sơ chuyên môn và ghim Vị trí cơ sở để chờ quản trị viên duyệt trước khi nhận đơn.";
        }

        if (!hasApprovedProfile(profiles)) {
            for (QualificationProfile p : profiles) {
                if (p.getApprovalStatus() == ApprovalStatus.PENDING_APPROVAL) {
                    return "Hồ sơ chuyên môn của bạn đang chờ quản trị viên duyệt. Sau khi được duyệt, các chức năng nhận đơn sẽ tự động mở khóa.";
                }
            }
            return "Hồ sơ chuyên môn của bạn đã bị từ chối. Vui lòng tải lên lại file chứng chỉ mới ở tab Hồ sơ chuyên môn.";
        }

        if (technician.getBaseLocation() == null) {
            return "Hồ sơ chuyên môn đã được duyệt! Bạn hãy ghim Vị trí cơ sở để bật Sẵn sàng nhận đơn.";
        }

        return null;
    }

    // 1. Cập nhật họ tên, số điện thoại (đúng 10 số), CCCD (đúng 12 số)
    public String updatePersonalInfo(Account account, String fullName, String phone, String nationalId) {
        if (fullName == null || fullName.isBlank() || phone == null || phone.isBlank()) {
            return "Họ tên và số điện thoại không được để trống.";
        }

        String cleanName = fullName.trim();
        String cleanPhone = phone.trim();
        if (!cleanPhone.matches("[0-9]{10}")) {
            return "Số điện thoại phải gồm đúng 10 chữ số.";
        }

        String cleanNationalId = (nationalId == null || nationalId.isBlank()) ? null : nationalId.trim();
        if (cleanNationalId != null && !cleanNationalId.matches("[0-9]{12}")) {
            return "Số CCCD phải gồm đúng 12 chữ số.";
        }

        Long userId = account.getUser().getUserId();
        if (accountDAO.existsByNationalId(cleanNationalId, userId)) {
            return "Số CCCD này đã được đăng ký ở tài khoản khác.";
        }

        if (account.getRole() == Role.CUSTOMER) {
            Customer customer = customerDAO.findByIdWithAddresses(userId);
            customer.updateInfo(cleanName, cleanPhone);
            customer.setNationalId(cleanNationalId);
            customerDAO.update(customer);
        } else if (account.getRole() == Role.TECHNICIAN) {
            Technician tech = technicianDAO.findById(userId);
            tech.updateInfo(cleanName, cleanPhone);
            tech.setNationalId(cleanNationalId);
            technicianDAO.update(tech);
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

    // 3a. Khách thêm địa chỉ đã lưu
    public String addCustomerAddress(Long userId, String address, String latStr, String lngStr) {
        if (address == null || address.isBlank()) {
            return "Vui lòng nhập địa chỉ cụ thể.";
        }

        Double lat = parseDouble(latStr);
        Double lng = parseDouble(lngStr);
        if (!isValidCoordinate(lat, lng)) {
            return "Vị trí không hợp lệ. Vui lòng ghim lại trên bản đồ.";
        }

        Customer customer = customerDAO.findByIdWithAddresses(userId);
        String cleanAddress = address.trim();
        if (findMatchingAddress(customer.getAddresses(), cleanAddress, lat, lng) != null) {
            return "Địa chỉ này đã có trong danh sách đã lưu.";
        }

        customer.getAddresses().add(new Location(cleanAddress, lat, lng));
        customerDAO.update(customer);
        return null;
    }

    // 3b. Khách xóa địa chỉ đã lưu
    public String deleteCustomerAddress(Long userId, String address, String latStr, String lngStr) {
        Double lat = parseDouble(latStr);
        Double lng = parseDouble(lngStr);

        Customer customer = customerDAO.findByIdWithAddresses(userId);
        Location toRemove = findMatchingAddress(customer.getAddresses(), address, lat, lng);
        if (toRemove == null) {
            return "Địa chỉ không còn trong danh sách.";
        }

        customer.getAddresses().remove(toRemove);
        customerDAO.update(customer);
        return null;
    }

    // 4. Thợ nộp hoặc cập nhật hồ sơ chuyên môn kèm file chứng chỉ (BR02)
    public String submitQualification(Long userId, String categoryIdStr, String yearsStr, Part filePart) {
        Long categoryId = parseLong(categoryIdStr);
        if (categoryId == null || categoryId <= 0) {
            return "Vui lòng chọn nhóm dịch vụ hợp lệ.";
        }

        ServiceCategory category = categoryDAO.findById(categoryId);
        if (category == null) {
            return "Nhóm dịch vụ đã chọn không còn tồn tại.";
        }

        Integer years = parseInt(yearsStr);
        if (years == null || years < 0 || years > 50) {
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
                existing.setCertificate(savedCertificatePath);
                existing.setExperienceYears(years);
                existing.setApprovalStatus(ApprovalStatus.PENDING_APPROVAL);
                existing.setApprovedBy(null);
                profileDAO.update(existing);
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
    public boolean canViewCertificate(Account viewer, String pathInfo) {
        if (viewer == null || pathInfo == null || pathInfo.length() <= 1) {
            return false;
        }
        String fileName = pathInfo.substring(1);
        if (fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) {
            return false;
        }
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
        if (pathInfo == null || pathInfo.length() <= 1) {
            return null;
        }
        String fileName = pathInfo.substring(1);
        if (fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) {
            return null;
        }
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

        Double lat = parseDouble(latStr);
        Double lng = parseDouble(lngStr);
        if (!isValidCoordinate(lat, lng)) {
            return "Vị trí không hợp lệ. Vui lòng ghim lại trên bản đồ.";
        }

        Technician tech = technicianDAO.findById(userId);
        tech.setBaseLocation(new Location(address.trim(), lat, lng));
        technicianDAO.update(tech);
        return null;
    }

    // 6. Thợ bật hoặc tắt trạng thái sẵn sàng; chỉ cho bật khi đã có hồ sơ APPROVED và vị trí cơ sở
    public String toggleAvailability(Long userId) {
        Technician tech = technicianDAO.findById(userId);
        if (tech.getAvailabilityStatus() == AvailabilityStatus.AVAILABLE) {
            tech.updateStatus(AvailabilityStatus.UNAVAILABLE);
            technicianDAO.update(tech);
            return null;
        }

        List<QualificationProfile> profiles = profileDAO.findByTechnicianId(userId);
        if (!hasApprovedProfile(profiles)) {
            return "Bạn cần có ít nhất một hồ sơ chuyên môn được quản trị viên duyệt trước khi bật Sẵn sàng.";
        }

        if (tech.getBaseLocation() == null) {
            return "Bạn cần ghim Vị trí cơ sở trước khi bật Sẵn sàng.";
        }

        tech.updateStatus(AvailabilityStatus.AVAILABLE);
        technicianDAO.update(tech);
        return null;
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

    private Location findMatchingAddress(List<Location> addresses, String address, Double lat, Double lng) {
        if (address == null || !isValidCoordinate(lat, lng)) {
            return null;
        }
        for (Location loc : addresses) {
            if (loc.getAddress().equals(address)
                    && Double.compare(loc.getLatitude(), lat) == 0
                    && Double.compare(loc.getLongitude(), lng) == 0) {
                return loc;
            }
        }
        return null;
    }

    private boolean isValidCoordinate(Double lat, Double lng) {
        return lat != null && lng != null
                && Double.isFinite(lat) && Double.isFinite(lng)
                && lat >= -90 && lat <= 90
                && lng >= -180 && lng <= 180;
    }

    private Double parseDouble(String val) {
        if (val == null || val.isBlank()) {
            return null;
        }
        try {
            double d = Double.parseDouble(val.trim());
            return Double.isFinite(d) ? d : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Long parseLong(String val) {
        if (val == null || val.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(val.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer parseInt(String val) {
        if (val == null || val.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(val.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
