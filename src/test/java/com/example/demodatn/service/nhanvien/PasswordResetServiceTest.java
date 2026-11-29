package com.example.demodatn.service.nhanvien;

import com.example.demodatn.entity.nhanvien.User;
import com.example.demodatn.repository.nhanvien.UserRepository;
import com.example.demodatn.service.nhanvien.PasswordResetService.RequestResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PasswordResetServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final AccountMailService mail = mock(AccountMailService.class);
    private final TransactionTemplate tx = mock(TransactionTemplate.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private PasswordResetService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new PasswordResetService(users, encoder, mail, tx);
        ReflectionTestUtils.setField(service, "secret", "test-secret-key-for-password-reset");
        ReflectionTestUtils.setField(service, "publicUrl", "http://localhost:8080");

        user = new User();
        user.setId(42);
        user.setUsername("khachhang01");
        user.setFullName("Nguyễn Văn A");
        user.setEmail("user@example.com");
        user.setStatus(true);
        user.setMustChangePassword(true);
        user.setPassword(encoder.encode("OldPass@123"));

        when(users.findAllByAnyEmail("user@example.com")).thenReturn(List.of(user));
        when(users.findByUsername("khachhang01")).thenReturn(Optional.of(user));
        when(users.findById(42)).thenReturn(Optional.of(user));
        when(users.lockById(42)).thenReturn(Optional.of(user));
        when(users.customerEmails(42)).thenReturn(List.of("user@example.com"));
        when(users.employeeEmails(42)).thenReturn(List.of());
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tx.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> cb = inv.getArgument(0);
            return cb.doInTransaction(null);
        });
    }

    @Test
    void requestReset_sendsConfirmationLinkAndEnforcesCooldown() {
        when(mail.sendPasswordResetMail(eq("user@example.com"), eq("Nguyễn Văn A"), eq("khachhang01"), anyString(), eq(15L)))
                .thenReturn(true);

        RequestResult first = service.requestReset("user@example.com");
        assertEquals(RequestResult.SENT, first);

        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(mail).sendPasswordResetMail(eq("user@example.com"), eq("Nguyễn Văn A"), eq("khachhang01"), linkCaptor.capture(), eq(15L));
        String link = linkCaptor.getValue();
        assertTrue(link.startsWith("http://localhost:8080/reset-password?token="));

        RequestResult second = service.requestReset("user@example.com");
        assertEquals(RequestResult.COOLDOWN, second);
        verify(mail, times(1)).sendPasswordResetMail(anyString(), anyString(), anyString(), anyString(), anyLong());
    }

    @Test
    void requestReset_returnsNotFoundForUnknownIdentifier() {
        when(users.findAllByAnyEmail("missing@example.com")).thenReturn(List.of());
        assertEquals(RequestResult.NOT_FOUND, service.requestReset("missing@example.com"));
        assertEquals(RequestResult.NOT_FOUND, service.requestReset("   "));
        verifyNoInteractions(mail);
    }

    @Test
    void validateToken_acceptsValidAndRejectsTamperedToken() {
        String token = requestAndExtractToken();
        assertTrue(service.validateToken(token).isPresent());

        String[] parts = token.split("\\.");
        char flipped = parts[1].charAt(0) == 'A' ? 'B' : 'A';
        String tampered = parts[0] + "." + flipped + parts[1].substring(1);
        assertTrue(service.validateToken(tampered).isEmpty());
        assertTrue(service.validateToken("").isEmpty());
        assertTrue(service.validateToken(null).isEmpty());
    }

    @Test
    void resetPassword_enforcesStrongPolicyAndConfirmation() {
        String token = requestAndExtractToken();

        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(token, "Ab1!", "Ab1!"));
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(token, "abcdef1!", "abcdef1!"));
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(token, "ABCDEF1!", "ABCDEF1!"));
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(token, "Abcdefg!", "Abcdefg!"));
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(token, "Abcdefg1", "Abcdefg1"));
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(token, "Strong@123", "Different@123"));

        verify(users, never()).save(any());
        verify(mail, never()).sendPasswordChangedMail(anyString(), anyString(), anyString());
    }

    @Test
    void resetPassword_updatesPasswordSendsMailAndInvalidatesToken() {
        String token = requestAndExtractToken();
        when(mail.sendPasswordChangedMail("user@example.com", "Nguyễn Văn A", "khachhang01")).thenReturn(true);

        service.resetPassword(token, "NewStrong@123", "NewStrong@123");

        assertTrue(encoder.matches("NewStrong@123", user.getPassword()));
        assertFalse(encoder.matches("OldPass@123", user.getPassword()));
        assertFalse(user.getMustChangePassword());
        verify(users).save(user);
        verify(mail).sendPasswordChangedMail("user@example.com", "Nguyễn Văn A", "khachhang01");

        // Token chỉ dùng được 1 lần vì password hash đã đổi
        assertTrue(service.validateToken(token).isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> service.resetPassword(token, "Another@123", "Another@123"));
    }

    private String requestAndExtractToken() {
        when(mail.sendPasswordResetMail(anyString(), anyString(), anyString(), anyString(), anyLong()))
                .thenReturn(true);
        assertEquals(RequestResult.SENT, service.requestReset("khachhang01"));
        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(mail).sendPasswordResetMail(anyString(), anyString(), anyString(), linkCaptor.capture(), anyLong());
        String link = linkCaptor.getValue();
        return link.substring(link.indexOf("token=") + "token=".length());
    }
}
