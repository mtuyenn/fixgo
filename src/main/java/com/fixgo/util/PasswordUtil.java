package com.fixgo.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

// băm mật khẩu có salt, giống lớp PasswordUtil trong sách Murach
// cột password_hash lưu dạng: salt:hash
// TV 4 dùng hashAndSaltPassword() khi đăng ký và đổi mật khẩu
public class PasswordUtil {

    private PasswordUtil() {
    }

    // băm một chuỗi bằng SHA-256, trả về chuỗi hex
    public static String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.reset();
            md.update(password.getBytes(StandardCharsets.UTF_8));
            byte[] mdArray = md.digest();

            StringBuilder sb = new StringBuilder(mdArray.length * 2);
            for (byte b : mdArray) {
                int v = b & 0xff;
                if (v < 16) {
                    sb.append('0');
                }
                sb.append(Integer.toHexString(v));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("Không băm được mật khẩu", e);
        }
    }

    // tạo salt ngẫu nhiên 32 byte
    public static String getSalt() {
        SecureRandom random = new SecureRandom();
        byte[] saltBytes = new byte[32];
        random.nextBytes(saltBytes);
        return Base64.getEncoder().encodeToString(saltBytes);
    }

    // dùng khi đăng ký: trả về chuỗi salt:hash để lưu vào Account
    public static String hashAndSaltPassword(String password) {
        String salt = getSalt();
        return salt + ":" + hashPassword(password + salt);
    }

    // dùng khi đăng nhập: so mật khẩu người dùng gõ với chuỗi salt:hash đã lưu
    public static boolean checkPassword(String password, String saltAndHash) {
        if (password == null || saltAndHash == null) {
            return false;
        }
        int index = saltAndHash.indexOf(':');
        if (index < 0) {
            return false;
        }
        String salt = saltAndHash.substring(0, index);
        String hash = saltAndHash.substring(index + 1);
        return hashPassword(password + salt).equals(hash);
    }
}
