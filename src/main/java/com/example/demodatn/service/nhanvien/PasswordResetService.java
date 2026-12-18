package com.example.demodatn.service.nhanvien;

import com.example.demodatn.entity.nhanvien.User;
import com.example.demodatn.repository.nhanvien.UserRepository;
import com.example.demodatn.util.StrongPasswordPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Quên mật khẩu: tạo liên kết xác nhận (token ký HMAC, hết hạn sau 15 phút, chỉ dùng được 1 lần
 * vì gắn với dấu vân tay của mật khẩu hiện tại), đặt lại mật khẩu và gửi mail thông báo.
 * Không cần thêm bảng mới trong database.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetService {
    public static final long TOKEN_TTL_SECONDS = 15 * 60;
    private static final long RESEND_COOLDOWN_SECONDS = 60;

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AccountMailService mail;
    private final TransactionTemplate tx;

    @Value("${shop.password-reset.secret:F6S-Store-password-reset-secret-key-2026}") private String secret;
    @Value("${shop.public-url:${shop.public-base-url:http://localhost:8080}}") private String publicUrl;

    private final Map<String, Instant> lastRequest = new ConcurrentHashMap<>();

    public enum RequestResult { SENT, NOT_FOUND, COOLDOWN, MAIL_FAILED }

    public record ResetTarget(User user, String email) { }

    /** Gửi mail chứa liên kết xác nhận đặt lại mật khẩu. */
    public RequestResult requestReset(String identifier) {
        String key = identifier == null ? "" : identifier.trim();
        if (key.isEmpty()) return RequestResult.NOT_FOUND;
        Optional<ResetTarget> target = resolve(key);
        if (target.isEmpty()) return RequestResult.NOT_FOUND;

        User user = target.get().user();
        String email = target.get().email();
        String throttleKey = "u" + user.getId();
        Instant now = Instant.now();
        Instant last = lastRequest.get(throttleKey);
        if (last != null && last.plusSeconds(RESEND_COOLDOWN_SECONDS).isAfter(now)) return RequestResult.COOLDOWN;

        String token = createToken(user, now.plusSeconds(TOKEN_TTL_SECONDS));
        String link = publicUrl.replaceAll("/+$", "") + "/reset-password?token=" + token;
        boolean sent = mail.sendPasswordResetMail(email, displayName(user), user.getUsername(), link, TOKEN_TTL_SECONDS / 60);
        if (!sent) return RequestResult.MAIL_FAILED;
        lastRequest.put(throttleKey, now);
        return RequestResult.SENT;
    }

    /** Kiểm tra token, trả về tài khoản nếu hợp lệ. */
    public Optional<User> validateToken(String token) {
        try {
            if (token == null || token.isBlank() || token.length() > 512) return Optional.empty();
            String[] parts = token.split("\\.");
            if (parts.length != 2) return Optional.empty();
            byte[] expectedSig = hmac(parts[0]);
            byte[] givenSig = Base64.getUrlDecoder().decode(parts[1]);
            if (!MessageDigest.isEqual(expectedSig, givenSig)) return Optional.empty();
            String[] payload = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8).split(":");
            if (payload.length != 3) return Optional.empty();
            int userId = Integer.parseInt(payload[0]);
            long expiry = Long.parseLong(payload[1]);
            if (Instant.now().getEpochSecond() > expiry) return Optional.empty();
            Optional<User> user = users.findById(userId);
            if (user.isEmpty() || !Boolean.TRUE.equals(user.get().getStatus())) return Optional.empty();
            if (!MessageDigest.isEqual(fingerprint(user.get().getPassword()).getBytes(StandardCharsets.UTF_8),
                    payload[2].getBytes(StandardCharsets.UTF_8))) return Optional.empty();
            return user;
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    /** Đặt lại mật khẩu. Ném IllegalArgumentException với thông báo lỗi khi không hợp lệ. */
    public void resetPassword(String token, String newPassword, String confirmPassword) {
        User user = validateToken(token).orElseThrow(() ->
                new IllegalArgumentException("Liên kết đặt lại mật khẩu không hợp lệ hoặc đã hết hạn. Vui lòng yêu cầu lại."));
        List<String> errors = StrongPasswordPolicy.violations(newPassword);
        if (!errors.isEmpty()) throw new IllegalArgumentException(String.join(" ", errors));
        if (!Objects.equals(newPassword, confirmPassword)) throw new IllegalArgumentException("Mật khẩu xác nhận không khớp.");
        if (encoder.matches(newPassword, user.getPassword())) throw new IllegalArgumentException("Mật khẩu mới phải khác mật khẩu hiện tại.");

        String expectedHash = user.getPassword();
        User saved = tx.execute(status -> {
            User locked = users.lockById(user.getId()).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
            if (!Objects.equals(locked.getPassword(), expectedHash))
                throw new IllegalArgumentException("Liên kết đặt lại mật khẩu đã được sử dụng. Vui lòng yêu cầu lại.");
            locked.setPassword(encoder.encode(newPassword));
            locked.setMustChangePassword(false);
            return users.save(locked);
        });
        lastRequest.remove("u" + saved.getId());

        String email = emailOf(saved);
        if (email != null) {
            boolean sent = mail.sendPasswordChangedMail(email, displayName(saved), saved.getUsername());
            if (!sent) log.warn("Không gửi được mail thông báo đổi mật khẩu cho tài khoản {}", saved.getUsername());
        }
    }

    // Xử lý chức năng resolve
    private Optional<ResetTarget> resolve(String identifier) {
        List<User> candidates;
        if (identifier.contains("@")) {
            candidates = users.findAllByAnyEmail(identifier);
        } else {
            candidates = users.findByUsername(identifier).map(List::of).orElse(List.of());
        }
        return candidates.stream()
                .filter(u -> Boolean.TRUE.equals(u.getStatus()))
                .map(u -> new ResetTarget(u, identifier.contains("@") ? identifier : emailOf(u)))
                .filter(t -> t.email() != null && !t.email().isBlank())
                .findFirst();
    }

    // Xử lý chức năng of
    private String emailOf(User user) {
        return users.customerEmails(user.getId()).stream().filter(e -> e != null && !e.isBlank()).findFirst()
                .or(() -> users.employeeEmails(user.getId()).stream().filter(e -> e != null && !e.isBlank()).findFirst())
                .orElse(user.getEmail() != null && !user.getEmail().isBlank() ? user.getEmail() : null);
    }

    // Xử lý chức năng name
    private String displayName(User user) {
        return user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : user.getUsername();
    }

    // Tạo mới token
    private String createToken(User user, Instant expiry) {
        String payload = user.getId() + ":" + expiry.getEpochSecond() + ":" + fingerprint(user.getPassword());
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return encoded + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(hmac(encoded));
    }

    // Xử lý chức năng hmac
    private byte[] hmac(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("Không tạo được chữ ký token", ex);
        }
    }

    // Xử lý chức năng fingerprint
    private static String fingerprint(String passwordHash) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(String.valueOf(passwordHash).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 16);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
