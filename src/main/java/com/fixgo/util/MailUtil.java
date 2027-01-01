package com.fixgo.util;

import jakarta.mail.*;
import jakarta.mail.internet.*;
import java.security.SecureRandom;
import java.util.Properties;

public class MailUtil {

    private static final String email = System.getenv("HOMEFIX_EMAIL");
    private static final String password = System.getenv("HOMEFIX_PASSWORD");

    private static final SecureRandom RANDOM = new SecureRandom();

    private MailUtil() {
    }

    // kiểm tra máy chủ đã cấu hình email và mật khẩu ứng dụng chưa
    public static boolean isConfigured() {
        return email != null && !email.isBlank()
                && password != null && !password.isBlank();
    }

    // Chỉ trả mã để lưu vào session sau khi gửi email thành công.
    public static String sendVerificationEmail(String toEmail) throws MessagingException {
        if (!isConfigured()) {
            throw new MessagingException("Thiếu cấu hình HOMEFIX_EMAIL hoặc HOMEFIX_PASSWORD");
        }

        String code = String.valueOf(100000 + RANDOM.nextInt(900000));
        Properties props = new Properties();
        props.put("mail.smtp.host", "smtp.gmail.com");
        props.put("mail.smtp.port", "587");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");

        MimeMessage message = new MimeMessage(Session.getInstance(props));
        message.setFrom(new InternetAddress(email));
        message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail));
        message.setSubject("Mã xác minh tài khoản HomeFix", "UTF-8");
        message.setText("Xin chào,\n\n"
                + "Mã xác minh đăng ký tài khoản HomeFix của bạn là: " + code + "\n"
                + "Mã này có hiệu lực trong 5 phút.\n\n"
                + "Trân trọng,\nĐội ngũ HomeFix", "UTF-8");

        Transport.send(message, email, password);
        return code;
    }
}
