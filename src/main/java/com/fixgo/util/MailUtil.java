package com.fixgo.util;

import jakarta.mail.*;
import jakarta.mail.internet.*;
import java.util.*;

public class MailUtil {

    private static final String email = System.getenv("HOMEFIX_EMAIL");
    private static final String password = System.getenv("HOMEFIX_PASSWORD");

    // tạo mã xác minh ngẫu nhiên 6 chữ số (100000 -> 999999)
    public static String generateCode() {
        Random random = new Random();
        int number = 100000 + random.nextInt(900000);
        return String.valueOf(number);
    }

    // gửi email mã xác minh qua Gmail SMTP
    public static void sendVerificationEmail(String toEmail, String code) throws MessagingException {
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