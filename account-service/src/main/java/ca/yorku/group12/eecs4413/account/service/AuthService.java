package ca.yorku.group12.eecs4413.account.service;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.Locale;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ca.yorku.group12.eecs4413.account.client.AccountNotificationClient;
import ca.yorku.group12.eecs4413.account.dto.AccountResponse;
import ca.yorku.group12.eecs4413.account.dto.LoginRequest;
import ca.yorku.group12.eecs4413.account.dto.RegisterRequest;
import ca.yorku.group12.eecs4413.account.dto.ResetPasswordRequest;
import ca.yorku.group12.eecs4413.account.entity.Account;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;
import ca.yorku.group12.eecs4413.account.entity.PasswordReset;
import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.repository.AccountRepository;
import ca.yorku.group12.eecs4413.account.repository.PasswordResetRepository;

@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetRepository passwordResetRepository;
    private final AccountNotificationClient notifications;
    private final ApplicationEventPublisher events;

    public AuthService(AccountRepository accountRepository, PasswordResetRepository passwordResetRepository,
            PasswordEncoder passwordEncoder, AccountNotificationClient notifications, ApplicationEventPublisher events) {
        this.accountRepository = accountRepository;
        this.passwordResetRepository = passwordResetRepository;
        this.passwordEncoder = passwordEncoder;
        this.notifications = notifications;
        this.events = events;
    }

    public AccountResponse registerCustomer(RegisterRequest request) {
        AccountResponse account = register(request, Role.CUSTOMER);
        // Queue the welcome email after signup succeeds.
        events.publishEvent(new CustomerRegistered(account.getAccountId(), account.getEmail()));
        return account;
    }

    public AccountResponse registerAdministrator(RegisterRequest request) {
        return register(request, Role.ADMIN);
    }

    private AccountResponse register(RegisterRequest request, Role role) {
        validateNewPassword(request.getPassword());
        String firstName = AccountService.validateName(request.getFirstName());
        String lastName = AccountService.validateName(request.getLastName());
        String email = AccountService.validateEmail(request.getEmail());
        if (accountRepository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }

        // Hash the password before saving the account.
        String hashedPassword = passwordEncoder.encode(request.getPassword());

        Account account = new Account(firstName, lastName, email, hashedPassword, role, AccountStatus.ACTIVE);

        Account savedAccount;
        try {
            savedAccount = accountRepository.save(account);
        } catch (DataIntegrityViolationException error) {
            // Another signup may have saved this email after the first check.
            if (accountRepository.existsByEmail(email)) {
                throw new EmailAlreadyRegisteredException();
            }
            throw error;
        }

        return new AccountResponse(
                savedAccount.getAccountID(),
                savedAccount.getFirstName(),
                savedAccount.getLastName(),
                savedAccount.getEmail(),
                savedAccount.getRole(),
                savedAccount.getStatus(),
                savedAccount.getCreatedAt()
        );
    }

    public AccountResponse login(LoginRequest request) {
        if (request.getAccountId() == null || request.getPassword() == null) {
            throw new IllegalArgumentException("Invalid account ID or password.");
        }
        Account account = accountRepository.findById(request.getAccountId())
                .orElseThrow(() -> new IllegalArgumentException("Invalid account ID or password."));
        if (!passwordEncoder.matches(request.getPassword(), account.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid account ID or password.");
        }
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new InactiveAccountException(account.getStatus());
        }

        return new AccountResponse(account.getAccountID(), account.getFirstName(), account.getLastName(),
                account.getEmail(), account.getRole(), account.getStatus(), account.getCreatedAt());
    }

    public static class InactiveAccountException extends RuntimeException {
        private final AccountStatus status;

        InactiveAccountException(AccountStatus status) {
            this.status = status;
        }

        public AccountStatus status() {
            return status;
        }
    }

    @Transactional
    public void requestPasswordReset(Long accountId) {
        Account account = accountRepository.findByIdForUpdate(accountId).orElse(null);
        if (account == null || account.getRole() != Role.CUSTOMER) {
            return;
        }

        // Keep repeat requests from sending too many emails.
        OffsetDateTime now = OffsetDateTime.now();
        var previousResets = passwordResetRepository.findAllByAccountAndUsedFalse(account);
        if (previousResets.stream().anyMatch(reset -> reset.getCreatedAt().isAfter(now.minusMinutes(1)))) {
            return;
        }
        previousResets.forEach(PasswordReset::invalidate);

        // Save a hash of the code and send the original code by email.
        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        passwordResetRepository.save(new PasswordReset(account, passwordEncoder.encode(code), now.plusMinutes(10)));
        notifications.sendCode(accountId, account.getEmail(), code);
    }

    // Keep the failed attempt count even when the submitted code is rejected.
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public String verifyPasswordReset(Long accountId, String code) {
        if (accountId == null || code == null || !code.matches("[0-9]{6}")) {
            throw new IllegalArgumentException("Invalid account or verification code.");
        }
        PasswordReset reset = findActivePasswordReset(findResetAccount(accountId));
        verifyResetCode(reset, code);

        // Replace the email code with a one-time token for the password form.
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        reset.replaceCodeWithResetToken(passwordEncoder.encode(token));
        passwordResetRepository.save(reset);
        return token;
    }

    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public void resetPassword(ResetPasswordRequest request) {
        String token = request.getResetToken();
        String code = request.getCode();
        if (request.getAccountId() == null || (token != null
                ? !token.matches("[A-Za-z0-9_-]{43}")
                : code == null || !code.matches("[0-9]{6}"))) {
            throw new IllegalArgumentException("Invalid account or password reset credentials.");
        }
        String newPassword = request.getNewPassword();
        validateNewPassword(newPassword);

        Account account = findResetAccount(request.getAccountId());
        PasswordReset reset = findActivePasswordReset(account);
        if (token != null) {
            if (!reset.hasResetToken() || !passwordEncoder.matches(token, reset.getResetTokenHash())) {
                throw new IllegalArgumentException("Invalid password reset token.");
            }
        } else {
            // Accept the combined code-and-password request from older clients.
            verifyResetCode(reset, code);
        }

        account.updatePassword(passwordEncoder.encode(newPassword));
        accountRepository.save(account);
        reset.markAsUsed();
        passwordResetRepository.save(reset);
    }

    private Account findResetAccount(Long accountId) {
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new IllegalArgumentException("Invalid account or verification code."));
        if (account.getRole() != Role.CUSTOMER) {
            throw new IllegalArgumentException("Invalid account or verification code.");
        }
        return account;
    }

    private PasswordReset findActivePasswordReset(Account account) {
        PasswordReset reset = passwordResetRepository.findTopByAccountAndUsedFalseOrderByCreatedAtDesc(account)
                .orElseThrow(() -> new IllegalArgumentException("No active password-reset request found."));
        if (reset.getExpiresAt().isBefore(OffsetDateTime.now())) {
            throw new IllegalArgumentException("Verification code has expired.");
        }
        return reset;
    }

    private void verifyResetCode(PasswordReset reset, String code) {
        if (reset.hasResetToken()) {
            throw new IllegalArgumentException("Verification code has already been used.");
        }
        if (reset.getAttempts() >= 3) {
            throw new IllegalArgumentException("Maximum verification attempts reached. Request a new code.");
        }
        if (!passwordEncoder.matches(code, reset.getVerificationCode())) {
            reset.incrementAttempts();
            passwordResetRepository.save(reset);
            throw new IllegalArgumentException("Incorrect verification code.");
        }
    }

    private static void validateNewPassword(String password) {
        if (password == null || password.codePointCount(0, password.length()) < 8) {
            throw new IllegalArgumentException("Use at least 8 characters for your password.");
        }
        if (password.codePoints().noneMatch(Character::isUpperCase)
                || password.codePoints().noneMatch(Character::isLowerCase)
                || password.codePoints().noneMatch(Character::isDigit)) {
            throw new IllegalArgumentException("Include an uppercase letter, a lowercase letter, and a number.");
        }
        // Check the encoded length before passing the password to BCrypt.
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Your password is too long. Try a shorter password.");
        }
    }

    public record CustomerRegistered(long accountId, String email) {}

    public static class EmailAlreadyRegisteredException extends RuntimeException {
        public EmailAlreadyRegisteredException() {
            super("This email is already registered.");
        }
    }
}
