package com.fixgo.util;

import com.fixgo.model.entity.common.Location;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

public class FormUtil {
    private FormUtil() {
    }

    // Sau redirect, thông báo chỉ xuất hiện một lần.
    public static void showMessages(HttpServletRequest request, String... names) {
        HttpSession session = request.getSession();
        for (String name : names) {
            request.setAttribute(name, session.getAttribute(name));
            session.removeAttribute(name);
        }
    }

    // Dùng cùng quy tắc cho đăng ký và sửa hồ sơ.
    public static String contactError(String phone, String nationalId) {
        if (!phone.trim().matches("[0-9]{10}")) return "Số điện thoại phải gồm đúng 10 chữ số.";
        if (nationalId != null && !nationalId.isBlank() && !nationalId.trim().matches("[0-9]{12}")) {
            return "Số CCCD phải gồm đúng 12 chữ số.";
        }
        return null;
    }

    // Dữ liệu nhập sai trả về null để từng form tự báo lỗi.
    public static Long positiveId(String text) {
        if (text == null) return null;
        try {
            long id = Long.parseLong(text.trim());
            return id > 0 ? id : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static Location location(String address, String latitude, String longitude) {
        if (address == null || latitude == null || longitude == null) return null;
        try {
            return new Location(address.trim(), Double.valueOf(latitude), Double.valueOf(longitude));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
