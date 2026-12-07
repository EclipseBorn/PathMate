package edu.saranathan.pathmate.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    private static final String OTP_SALT = "pathmate_otp_salt_2026";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbc;
    private final ConcurrentHashMap<String, MockOtpRecord> mockStore = new ConcurrentHashMap<>();

    public OtpService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public String generateOtp() {
        return String.valueOf(100000 + RANDOM.nextInt(900000));
    }

    public String hashOtp(String otp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(OTP_SALT.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(otp.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(raw);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to hash OTP", e);
        }
    }

    public boolean isRateLimited(String email, String ip) {
        Instant oneHourAgo = Instant.now().minus(1, ChronoUnit.HOURS);
        try {
            Integer count = jdbc.queryForObject(
                    """
                    SELECT COUNT(*) FROM otp_audit_logs
                    WHERE (LOWER(email) = LOWER(?) OR ip_address = ?)
                      AND event_type IN ('OTP_SENT', 'OTP_RESEND_REQUESTED')
                      AND created_at >= ?
                    """,
                    Integer.class,
                    email, ip, Timestamp.from(oneHourAgo)
            );
            return count != null && count >= 5;
        } catch (Exception e) {
            log.warn("[OtpService] DB rate-limit check fallback: {}", e.getMessage());
            return false;
        }
    }

    public String requestNewOtp(String email, String ip, String ua) {
        if (isRateLimited(email, ip)) {
            throw new IllegalArgumentException(
                    "Too many verification codes requested. Max 5 requests per hour. Please try again later.");
        }

        String rawOtp = generateOtp();
        String hashedOtp = hashOtp(rawOtp);
        Instant expiresAt = Instant.now().plus(5, ChronoUnit.MINUTES);

        try {
            jdbc.update(
                    """
                    UPDATE otp_verifications
                    SET expires_at = NOW() - INTERVAL '1 second'
                    WHERE LOWER(email) = LOWER(?) AND is_verified = FALSE AND expires_at > NOW()
                    """,
                    email
            );

            jdbc.update(
                    """
                    INSERT INTO otp_verifications (email, hashed_otp, expires_at, attempt_count, is_verified, ip_address, user_agent)
                    VALUES (?, ?, ?, 0, FALSE, ?, ?)
                    """,
                    email, hashedOtp, Timestamp.from(expiresAt), ip, ua
            );

            Integer prevCount = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM otp_audit_logs WHERE LOWER(email) = LOWER(?)",
                    Integer.class,
                    email
            );
            String eventType = (prevCount != null && prevCount > 0) ? "OTP_RESEND_REQUESTED" : "OTP_SENT";

            jdbc.update(
                    """
                    INSERT INTO otp_audit_logs (email, event_type, ip_address, user_agent, details)
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    email, eventType, ip, ua, "OTP generated and saved. Expires at: " + expiresAt
            );
        } catch (Exception e) {
            log.warn("[OtpService] DB store fallback: {}", e.getMessage());
        }

        mockStore.put(email.toLowerCase(), new MockOtpRecord(hashedOtp, expiresAt, 0, false));
        return rawOtp;
    }

    public OtpVerifyResult verifyOtp(String email, String otp, String ip, String ua) {
        String hashedInput = hashOtp(otp);

        try {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    """
                    SELECT id, hashed_otp, expires_at, attempt_count, is_verified
                    FROM otp_verifications
                    WHERE LOWER(email) = LOWER(?)
                    ORDER BY created_at DESC
                    LIMIT 1
                    """,
                    email
            );

            if (!rows.isEmpty()) {
                Map<String, Object> row = rows.get(0);
                Object id = row.get("id");
                String dbHash = String.valueOf(row.get("hashed_otp"));
                Timestamp expTs = (Timestamp) row.get("expires_at");
                int attempts = row.get("attempt_count") instanceof Number n ? n.intValue() : 0;
                boolean verified = Boolean.TRUE.equals(row.get("is_verified"));

                if (verified) {
                    return new OtpVerifyResult(true, "Email already verified.");
                }
                if (expTs != null && expTs.toInstant().isBefore(Instant.now())) {
                    logAudit(email, "OTP_EXPIRED", ip, ua, "Attempted verification after expiry");
                    return new OtpVerifyResult(false, "Verification code has expired. Please request a new one.");
                }
                if (attempts >= 5) {
                    return new OtpVerifyResult(false, "Too many failed attempts. Please request a new code.");
                }
                if (!dbHash.equals(hashedInput)) {
                    jdbc.update("UPDATE otp_verifications SET attempt_count = attempt_count + 1 WHERE id = ?", id);
                    logAudit(email, "OTP_FAILED", ip, ua, "Invalid code entered");
                    return new OtpVerifyResult(false, "Invalid verification code. Please check and try again.");
                }

                jdbc.update("UPDATE otp_verifications SET is_verified = TRUE WHERE id = ?", id);
                logAudit(email, "OTP_VERIFIED", ip, ua, "Email verified successfully");
                return new OtpVerifyResult(true, "Email verified successfully.");
            }
        } catch (Exception e) {
            log.warn("[OtpService] DB verify fallback: {}", e.getMessage());
        }

        MockOtpRecord rec = mockStore.get(email.toLowerCase());
        if (rec == null) {
            return new OtpVerifyResult(false, "No verification code found. Please request a new one.");
        }
        if (rec.expiresAt().isBefore(Instant.now())) {
            return new OtpVerifyResult(false, "Verification code has expired. Please request a new one.");
        }
        if (rec.attemptCount() >= 5) {
            return new OtpVerifyResult(false, "Too many failed attempts. Please request a new code.");
        }
        if (!rec.hashedOtp().equals(hashedInput)) {
            mockStore.put(email.toLowerCase(),
                    new MockOtpRecord(rec.hashedOtp(), rec.expiresAt(), rec.attemptCount() + 1, false));
            return new OtpVerifyResult(false, "Invalid verification code.");
        }
        mockStore.put(email.toLowerCase(),
                new MockOtpRecord(rec.hashedOtp(), rec.expiresAt(), rec.attemptCount(), true));
        return new OtpVerifyResult(true, "Email verified successfully.");
    }

    public boolean isEmailVerified(String email) {
        try {
            Integer count = jdbc.queryForObject(
                    """
                    SELECT COUNT(*) FROM otp_verifications
                    WHERE LOWER(email) = LOWER(?) AND is_verified = TRUE
                      AND created_at >= NOW() - INTERVAL '30 minutes'
                    """,
                    Integer.class,
                    email
            );
            if (count != null && count > 0) return true;
        } catch (Exception ignored) {
        }
        MockOtpRecord rec = mockStore.get(email.toLowerCase());
        return rec != null && rec.isVerified();
    }

    private void logAudit(String email, String eventType, String ip, String ua, String details) {
        try {
            jdbc.update(
                    "INSERT INTO otp_audit_logs (email, event_type, ip_address, user_agent, details) VALUES (?, ?, ?, ?, ?)",
                    email, eventType, ip, ua, details
            );
        } catch (Exception ignored) {
        }
    }

    public record OtpVerifyResult(boolean valid, String message) {}
    private record MockOtpRecord(String hashedOtp, Instant expiresAt, int attemptCount, boolean isVerified) {}
}
