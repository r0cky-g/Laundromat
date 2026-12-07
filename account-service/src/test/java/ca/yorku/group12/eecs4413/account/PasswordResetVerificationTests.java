package ca.yorku.group12.eecs4413.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import ca.yorku.group12.eecs4413.account.client.AccountNotificationClient;
import ca.yorku.group12.eecs4413.account.dto.ResetPasswordRequest;
import ca.yorku.group12.eecs4413.account.entity.Account;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;
import ca.yorku.group12.eecs4413.account.entity.PasswordReset;
import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.repository.AccountRepository;
import ca.yorku.group12.eecs4413.account.repository.PasswordResetRepository;
import ca.yorku.group12.eecs4413.account.service.AuthService;

class PasswordResetVerificationTests {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final PasswordResetRepository resets = mock(PasswordResetRepository.class);
    private final AuthService auth = new AuthService(accounts, resets, encoder,
            mock(AccountNotificationClient.class), mock(ApplicationEventPublisher.class));
    private final Account customer = new Account("Test", "Customer", "customer@example.invalid",
            encoder.encode("OriginalPass1"), Role.CUSTOMER, AccountStatus.ACTIVE);
    private final PasswordReset reset = new PasswordReset(customer,
            encoder.encode("123456"), OffsetDateTime.now().plusMinutes(10));

    @BeforeEach
    void setUp() {
        when(accounts.findByIdForUpdate(6L)).thenReturn(Optional.of(customer));
        when(resets.findTopByAccountAndUsedFalseOrderByCreatedAtDesc(customer))
                .thenAnswer(invocation -> reset.isUsed() ? Optional.empty() : Optional.of(reset));
    }

    @Test
    void wrongCodeDoesNotIssueATokenOrChangeThePassword() {
        assertThrows(IllegalArgumentException.class, () -> auth.verifyPasswordReset(6L, "654321"));
        assertEquals(1, reset.getAttempts());
        assertFalse(reset.hasResetToken());
        verify(accounts, never()).save(customer);
    }

    @Test
    void verifiedCodeIssuesASingleUseTokenWithoutChangingThePassword() {
        String originalHash = customer.getPasswordHash();
        String token = auth.verifyPasswordReset(6L, "123456");
        assertEquals(originalHash, customer.getPasswordHash());
        assertThrows(IllegalArgumentException.class, () -> auth.verifyPasswordReset(6L, "123456"));

        var request = new ResetPasswordRequest(6L, null, token, "UpdatedPass2");
        auth.resetPassword(request);

        assertTrue(encoder.matches("UpdatedPass2", customer.getPasswordHash()));
        assertThrows(IllegalArgumentException.class, () -> auth.resetPassword(request));
    }

    @Test
    void newPasswordCannotBeSetWithoutTheVerifiedToken() {
        String unverifiedToken = "A".repeat(43);
        assertThrows(IllegalArgumentException.class, () -> auth.resetPassword(
                new ResetPasswordRequest(6L, null, unverifiedToken, "UpdatedPass2")));
        verify(accounts, never()).save(customer);
    }
}
