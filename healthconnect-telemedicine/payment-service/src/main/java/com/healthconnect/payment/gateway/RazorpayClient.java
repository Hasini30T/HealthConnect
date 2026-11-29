package com.healthconnect.payment.gateway;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.healthconnect.payment.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Thin wrapper around the Razorpay REST API (orders, signature check, refunds) - no SDK needed.
 * If razorpay.key-id / razorpay.key-secret are empty, {@link #isEnabled()} is false and the
 * service runs in SIMULATION mode instead (see PaymentService).
 */
@Component
public class RazorpayClient {

    private static final String BASE_URL = "https://api.razorpay.com/v1";

    private final String keyId;
    private final String keySecret;
    private final String currency;
    private final RestClient http = RestClient.create(BASE_URL);

    public RazorpayClient(@Value("${razorpay.key-id:}") String keyId,
                          @Value("${razorpay.key-secret:}") String keySecret,
                          @Value("${razorpay.currency:INR}") String currency) {
        this.keyId = keyId == null ? "" : keyId.trim();
        this.keySecret = keySecret == null ? "" : keySecret.trim();
        this.currency = currency;
    }

    public boolean isEnabled() {
        return !keyId.isBlank() && !keySecret.isBlank();
    }

    public String getKeyId() {
        return keyId;
    }

    public String getCurrency() {
        return currency;
    }

    /** Creates a Razorpay order and returns its id (order_xxx). Amount is in paise. */
    public String createOrder(long amountInPaise, String receipt) {
        Map<String, Object> body = Map.of("amount", amountInPaise, "currency", currency, "receipt", receipt);
        return postForId("/orders", body, "Could not create the Razorpay order");
    }

    /** Refunds a captured payment (rfnd_xxx is returned). Amount is in paise. */
    public String refund(String razorpayPaymentId, long amountInPaise, String reason) {
        Map<String, Object> body = Map.of("amount", amountInPaise, "notes", Map.of("reason", reason));
        return postForId("/payments/" + razorpayPaymentId + "/refund", body, "Razorpay refused the refund");
    }

    /** Razorpay signature = HMAC_SHA256(orderId + "|" + paymentId, key_secret), hex encoded. */
    public boolean verifySignature(String orderId, String paymentId, String signature) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keySecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = HexFormat.of().formatHex(
                    mac.doFinal((orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                    signature.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    private String postForId(String path, Map<String, Object> body, String errorMessage) {
        try {
            Map<?, ?> response = http.post()
                    .uri(path)
                    .headers(h -> h.setBasicAuth(keyId, keySecret))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (response == null || response.get("id") == null) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, errorMessage);
            }
            return response.get("id").toString();
        } catch (RestClientException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, errorMessage + ": " + e.getMessage());
        }
    }
}
