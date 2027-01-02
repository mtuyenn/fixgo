package com.fixgo.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

// tiện ích tạo link thanh toán và kiểm tra chữ ký HMAC-SHA512 của cổng VNPay Sandbox
public final class VnPayUtil {

    private static final DateTimeFormatter VNP_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final Properties PROPS = new Properties();

    static {
        try (InputStream in = VnPayUtil.class.getClassLoader().getResourceAsStream("vnpay.properties")) {
            if (in != null) {
                PROPS.load(in);
            }
        } catch (Exception ignored) {
        }
    }

    private VnPayUtil() {
    }

    public static String getHashSecret() {
        return config("VNPAY_HASH_SECRET", "vnpay.hashSecret", "FIXGODEMOSECRETKEY2026");
    }

    // tạo đường dẫn chuyển hướng sang VNPay Sandbox (số tiền nhân 100 theo chuẩn VNPay 2.1.0)
    public static String buildPaymentUrl(Long invoiceId, BigDecimal amountVnd,
                                         String returnUrl, String clientIp) {
        LocalDateTime now = LocalDateTime.now(VN_ZONE);
        String txnRef = "INV" + invoiceId + "T" + System.currentTimeMillis();

        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", config("VNPAY_TMN_CODE", "vnpay.tmnCode", "FIXGODEMO"));
        params.put("vnp_Amount", amountVnd.multiply(HUNDRED).toBigInteger().toString());
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_OrderInfo", "Thanh toan hoa don " + invoiceId);
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", returnUrl);
        params.put("vnp_IpAddr", (clientIp != null && !clientIp.isBlank()) ? clientIp : "127.0.0.1");
        params.put("vnp_CreateDate", now.format(VNP_FMT));
        params.put("vnp_ExpireDate", now.plusMinutes(15).format(VNP_FMT));

        String query = buildQuery(params);
        String hash = hmacSha512(getHashSecret(), query);
        String payUrl = config("VNPAY_PAY_URL", "vnpay.payUrl",
                "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html");
        return payUrl + "?" + query + "&vnp_SecureHash=" + hash;
    }

    // tách mã hóa đơn từ chuỗi vnp_TxnRef (dạng INV<invoiceId>T<timestamp>)
    public static Long parseInvoiceId(String txnRef) {
        if (txnRef == null || !txnRef.startsWith("INV")) {
            return null;
        }
        int end = txnRef.indexOf('T', 3);
        if (end <= 3) {
            return null;
        }
        try {
            long id = Long.parseLong(txnRef.substring(3, end));
            return id > 0 ? id : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // kiểm tra chữ ký HMAC-SHA512 và trạng thái giao dịch thành công ("00") khi VNPay gọi về
    public static boolean isSuccessResponse(Map<String, String> params) {
        if (params == null) {
            return false;
        }
        String receivedHash = params.get("vnp_SecureHash");
        if (receivedHash == null || receivedHash.isBlank()) {
            return false;
        }
        if (!"00".equals(params.get("vnp_ResponseCode"))
                || !"00".equals(params.get("vnp_TransactionStatus"))) {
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

    // đổi tham số vnp_Amount (đã nhân 100) về lại số tiền VND
    public static BigDecimal parseVnpAmount(String rawAmount) {
        if (rawAmount == null || rawAmount.isBlank()) {
            return null;
        }
        try {
            BigDecimal amount = new BigDecimal(rawAmount.trim()).divide(HUNDRED);
            return amount.signum() > 0 ? amount : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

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

    private static String config(String envKey, String propKey, String fallback) {
        String val = System.getenv(envKey);
        if (val == null || val.isBlank()) {
            val = PROPS.getProperty(propKey);
        }
        return (val != null && !val.isBlank()) ? val.trim() : fallback;
    }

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
