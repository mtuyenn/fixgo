package com.fixgo.util;

import jakarta.servlet.http.HttpServletRequest;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

// các hàm tiện ích ký và kiểm tra dữ liệu cho cổng thanh toán VNPay Sandbox (HMAC-SHA512)
public final class VnPayUtil {

    private static final DateTimeFormatter VNP_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final Properties CONFIG = loadConfig();

    private VnPayUtil() {
    }

    // đọc cấu hình từ file vnpay.properties trong resources
    private static Properties loadConfig() {
        Properties props = new Properties();
        try (InputStream in = VnPayUtil.class.getClassLoader().getResourceAsStream("vnpay.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (Exception ignored) {
        }
        return props;
    }

    public static String getTmnCode() {
        return readSetting("VNPAY_TMN_CODE", "vnpay.tmnCode", "FIXGODEMO");
    }

    public static String getHashSecret() {
        return readSetting("VNPAY_HASH_SECRET", "vnpay.hashSecret", "FIXGODEMOSECRETKEY2026");
    }

    public static String getPayUrl() {
        return readSetting("VNPAY_PAY_URL", "vnpay.payUrl",
                "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html");
    }

    // ưu tiên biến môi trường, nếu không có thì đọc từ vnpay.properties
    private static String readSetting(String envKey, String propKey, String fallback) {
        String env = System.getenv(envKey);
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        String val = CONFIG.getProperty(propKey);
        return (val != null && !val.isBlank()) ? val.trim() : fallback;
    }

    // tạo mã tham chiếu giao dịch vnp_TxnRef duy nhất cho hóa đơn thanh toán
    public static String buildTxnRef(String prefix, Long id) {
        return prefix + id + "T" + System.currentTimeMillis();
    }

    // tách lại mã hóa đơn từ chuỗi vnp_TxnRef khi VNPay gọi về
    public static Long parseIdFromTxnRef(String txnRef, String prefix) {
        if (txnRef == null || prefix == null || !txnRef.startsWith(prefix)) {
            return null;
        }
        int end = txnRef.indexOf('T', prefix.length());
        if (end <= prefix.length()) {
            return null;
        }
        String idPart = txnRef.substring(prefix.length(), end);
        try {
            long value = Long.parseLong(idPart);
            return value > 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // tạo đường dẫn chuyển hướng sang cổng thanh toán VNPay (số tiền nhân 100 theo chuẩn VNPay)
    public static String buildPaymentUrl(String txnRef, BigDecimal amountVnd, String orderInfo,
                                         String returnUrl, String clientIp) {
        LocalDateTime now = LocalDateTime.now(VN_ZONE);
        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", getTmnCode());
        params.put("vnp_Amount", amountVnd.multiply(HUNDRED).toBigInteger().toString());
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_OrderInfo", orderInfo);
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", returnUrl);
        params.put("vnp_IpAddr", (clientIp != null && !clientIp.isBlank()) ? clientIp : "127.0.0.1");
        params.put("vnp_CreateDate", now.format(VNP_FMT));
        params.put("vnp_ExpireDate", now.plusMinutes(15).format(VNP_FMT));

        String query = buildQuery(params);
        String hash = hmacSha512(getHashSecret(), query);
        return getPayUrl() + "?" + query + "&vnp_SecureHash=" + hash;
    }

    // kiểm tra chữ ký khi VNPay trả kết quả về để tránh giả mạo tham số trên URL
    public static boolean verifySignature(Map<String, String> params) {
        if (params == null) {
            return false;
        }
        String receivedHash = params.get("vnp_SecureHash");
        if (receivedHash == null || receivedHash.isBlank()) {
            return false;
        }
        Map<String, String> sorted = new TreeMap<>();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue();
            if (val != null && !val.isEmpty()
                    && !"vnp_SecureHash".equals(key)
                    && !"vnp_SecureHashType".equals(key)) {
                sorted.put(key, val);
            }
        }
        String expected = hmacSha512(getHashSecret(), buildQuery(sorted));
        return expected.equalsIgnoreCase(receivedHash);
    }

    // kiểm tra đầy đủ chữ ký, mã phản hồi và trạng thái giao dịch thành công từ VNPay
    public static boolean isSuccessResponse(Map<String, String> params) {
        if (!verifySignature(params)) {
            return false;
        }
        String responseCode = params.get("vnp_ResponseCode");
        String transactionStatus = params.get("vnp_TransactionStatus");
        return "00".equals(responseCode) && "00".equals(transactionStatus);
    }

    // đổi tham số vnp_Amount (đã nhân 100) từ VNPay về lại số tiền VND
    public static BigDecimal parseVnpAmount(Map<String, String> params) {
        if (params == null) {
            return null;
        }
        String raw = params.get("vnp_Amount");
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            BigDecimal amount = new BigDecimal(raw.trim()).divide(HUNDRED);
            return amount.signum() > 0 ? amount : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // gom các tham số trên request thành Map khi đón callback từ VNPay
    public static Map<String, String> extractParams(HttpServletRequest request) {
        Map<String, String> map = new HashMap<>();
        request.getParameterMap().forEach((key, values) -> {
            if (values != null && values.length > 0) {
                map.put(key, values[0]);
            }
        });
        return map;
    }

    // tạo đường dẫn callback đầy đủ dựa trên địa chỉ server hiện tại
    public static String buildReturnUrl(HttpServletRequest request, String path) {
        int port = request.getServerPort();
        String portPart = (port == 80 || port == 443) ? "" : ":" + port;
        return request.getScheme() + "://" + request.getServerName() + portPart
                + request.getContextPath() + path;
    }

    // ký chuỗi dữ liệu bằng thuật toán HMAC-SHA512 trả về chuỗi hex
    public static String hmacSha512(String key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            byte[] bytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Không thể ký dữ liệu VNPay", e);
        }
    }

    // ghép các tham số đã sắp xếp theo tên khóa thành chuỗi query
    private static String buildQuery(Map<String, String> sortedParams) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : sortedParams.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(URLEncoder.encode(entry.getKey(), StandardCharsets.US_ASCII));
            sb.append('=');
            sb.append(URLEncoder.encode(entry.getValue(), StandardCharsets.US_ASCII));
        }
        return sb.toString();
    }
}
