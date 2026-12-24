package com.fixgo.util;

import jakarta.mail.*;
import jakarta.mail.internet.*;
import java.security.SecureRandom;
import java.util.*;

public class MailUtil {

    private static final String email = System.getenv("HOMEFIX_EMAIL");
    private static final String password = System.getenv("HOMEFIX_PASSWORD");

    private static final long FIFTEEN_MINUTES_MS = 15 * 60 * 1000;
    private static final long RESEND_COOLDOWN_MS = 60 * 1000;
    private static final int MAX_SENDS_PER_WINDOW = 5;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<Long, List<Long>> SEND_HISTORY = new HashMap<>();
    private static final Map<Long, Integer> CODE_VERSIONS = new HashMap<>();

    private MailUtil() {
    }

    // kiểm tra máy chủ đã cấu hình email và mật khẩu ứng dụng chưa
    public static boolean isConfigured() {
        return email != null && !email.isBlank()
                && password != null && !password.isBlank();
    }

    // tạo mã xác minh ngẫu nhiên 6 chữ số an toàn (100000 -> 999999)
    public static String generateCode() {
        int number = 100000 + RANDOM.nextInt(900000);
        return String.valueOf(number);
    }

    // kiểm tra và ghi nhận lượt gửi OTP theo tài khoản (chờ 60 giây, tối đa 5 lần / 15 phút)
    // trả về chuỗi báo lỗi nếu vượt giới hạn, hoặc null nếu được phép gửi
    public static synchronized String checkAndRecordSend(Long accountId) {
        long now = System.currentTimeMillis();

        // dọn các lịch sử đã qua 15 phút
        SEND_HISTORY.entrySet().removeIf(entry -> {
            entry.getValue().removeIf(t -> now - t >= FIFTEEN_MINUTES_MS);
            return entry.getValue().isEmpty();
        });

        List<Long> timestamps = SEND_HISTORY.computeIfAbsent(accountId, k -> new ArrayList<>());

        if (!timestamps.isEmpty()) {
            long lastSent = timestamps.get(timestamps.size() - 1);
            long elapsed = now - lastSent;
            if (elapsed < RESEND_COOLDOWN_MS) {
                long waitSec = (RESEND_COOLDOWN_MS - elapsed + 999) / 1000;
                return "Vui lòng đợi " + waitSec + " giây nữa trước khi gửi lại mã.";
            }
        }

        if (timestamps.size() >= MAX_SENDS_PER_WINDOW) {
            return "Bạn đã yêu cầu gửi mã tối đa 5 lần trong 15 phút. Vui lòng thử lại sau.";
        }

        timestamps.add(now);
        return null;
    }

    // tăng phiên bản mã mới sau khi gửi thành công để vô hiệu hóa mã ở phiên cũ
    public static synchronized int nextCodeVersion(Long accountId) {
        int next = CODE_VERSIONS.getOrDefault(accountId, 0) + 1;
        CODE_VERSIONS.put(accountId, next);
        return next;
    }

    // kiểm tra mã trong session có phải phiên bản mới nhất của tài khoản không
    public static synchronized boolean isLatestCodeVersion(Long accountId, Integer version) {
        if (version == null) {
            return false;
        }
        return version.equals(CODE_VERSIONS.get(accountId));
    }

    // xóa bộ đếm của tài khoản sau khi đã kích hoạt thành công
    public static synchronized void clearTracking(Long accountId) {
        SEND_HISTORY.remove(accountId);
        CODE_VERSIONS.remove(accountId);
    }

    // gửi email mã xác minh qua Gmail SMTP
    public static void sendVerificationEmail(String toEmail, String code) throws MessagingException {
        if (!isConfigured()) {
            throw new MessagingException("Thiếu cấu hình HOMEFIX_EMAIL hoặc HOMEFIX_PASSWORD");
        }

        Properties props = new Properties();
        props.put("mail.smtp.host", "smtp.gmail.com");
        props.put("mail.smtp.port", "587");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");

        Session session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(email, password);
            }
        });

        MimeMessage message = new MimeMessage(session);
        message.setFrom(new InternetAddress(email));
        message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail));
        message.setSubject("Mã xác minh tài khoản HomeFix", "UTF-8");
        message.setText("Xin chào,\n\n"
                + "Mã xác minh đăng ký tài khoản HomeFix của bạn là: " + code + "\n"
                + "Mã này có hiệu lực trong 5 phút.\n\n"
                + "Trân trọng,\nĐội ngũ HomeFix", "UTF-8");

        Transport.send(message);
    }
}
