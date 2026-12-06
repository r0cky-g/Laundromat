package ca.yorku.group12.eecs4413.account.service;

import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;

import ca.yorku.group12.eecs4413.account.dto.RegisterRequest;
import ca.yorku.group12.eecs4413.account.dto.LoginRequest;
import ca.yorku.group12.eecs4413.account.dto.AccountResponse;

import ca.yorku.group12.eecs4413.account.entity.Account;
import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;

import ca.yorku.group12.eecs4413.account.repository.AccountRepository;
import ca.yorku.group12.eecs4413.account.entity.PasswordReset;
import java.security.SecureRandom;
import ca.yorku.group12.eecs4413.account.repository.PasswordResetRepository;
import ca.yorku.group12.eecs4413.account.dto.ResetPasswordRequest;
import org.springframework.transaction.annotation.Transactional;
import java.time.OffsetDateTime;
import java.util.List;

@Service
public class AuthService {

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetRepository passwordResetRepository;

    public AuthService(AccountRepository accountRepository, PasswordResetRepository passwordResetRepository, PasswordEncoder passwordEncoder) {

        this.accountRepository = accountRepository;
        this.passwordResetRepository = passwordResetRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public AccountResponse registerCustomer(RegisterRequest request) {
        // Check if the email is already registered
        if (accountRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }

        // Hash the customer's password
        String hashedPassword = passwordEncoder.encode(request.getPassword());

        // Create a new Account entity
        Account account = new Account(
        request.getFirstName(),
        request.getLastName(),
        request.getEmail(),
        hashedPassword,
        Role.CUSTOMER,
        AccountStatus.ACTIVE
     );

        // Save the account to the database
        Account savedAccount = accountRepository.save(account);

        // Return an AccountResponse DTO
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

    // Find the account using the account ID
    Account account = accountRepository.findById(request.getAccountId())
        .orElseThrow(() -> new IllegalArgumentException(
            "Invalid account ID or password."
        ));

    // Check whether the account is active
    if (account.getStatus() != AccountStatus.ACTIVE) {
        throw new IllegalArgumentException(
            "Your account is not active."
        );
    }

    // Check whether the provided password matches the stored hash
    if (!passwordEncoder.matches(
            request.getPassword(),
            account.getPasswordHash())) {

        throw new IllegalArgumentException(
            "Invalid account ID or password."
        );
    }

    // Return the account information
    return new AccountResponse(
        account.getAccountID(),
        account.getFirstName(),
        account.getLastName(),
        account.getEmail(),
        account.getRole(),
        account.getStatus(),
        account.getCreatedAt()
    );
    }
        

    private String generateVerificationCode() {
        SecureRandom random = new SecureRandom();
        int code = random.nextInt(1000000);
        return String.format("%06d", code);
    }

    @Transactional
    public void requestPasswordReset(Long accountId) {
        
        // Find the account
        Account account = accountRepository.findById(accountId)
            .orElseThrow(() -> new IllegalArgumentException(
                "Account not found."
            ));

        // Only customer accounts can reset their passwords
        if (account.getRole() != Role.CUSTOMER) {
            throw new IllegalArgumentException(
                "Password reset is only available for customer accounts."
            );
        }
            // Invalidate previous unused codes
        List<PasswordReset> previousResets =
            passwordResetRepository.findAllByAccountAndUsedFalse(account);

        for (PasswordReset reset : previousResets) {
            reset.invalidate();
        }

        passwordResetRepository.saveAll(previousResets);

        // Generate a 6-digit verification code
        String code = generateVerificationCode();

        // Hash the verification code before storing it
        String hashedCode = passwordEncoder.encode(code);

        // Create a password reset record
            PasswordReset passwordReset = new PasswordReset(
                account,
                hashedCode,
                OffsetDateTime.now().plusMinutes(10)
            );

        // Save the record
        passwordResetRepository.save(passwordReset);
        }

    
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public void resetPassword(ResetPasswordRequest request) {
        // Find the customer account
        Account account = accountRepository.findById(request.getAccountId()).orElseThrow(() -> new IllegalArgumentException(
                "Invalid account or verification code."
        ));
        
        // Only cutomers can reset their passwords
        if (account.getRole() != Role.CUSTOMER) {
            throw new IllegalArgumentException(
                "Invalid account or verification code."
            );
        }

        // Find the latest unused password-reset record
        PasswordReset reset = passwordResetRepository
            .findTopByAccountAndUsedFalseOrderByCreatedAtDesc(account)
            .orElseThrow(() -> new IllegalArgumentException(
                "No active password-reset request found."
            ));

        // Check whether the code has expired
        if (reset.getExpiresAt().isBefore(OffsetDateTime.now())) {
            throw new IllegalArgumentException(
                "Verification code has expired."
            );
        }

         // Check whether the maximum number of attempts has been reached
        if (reset.getAttempts() >= 3) {
            throw new IllegalArgumentException(
                "Maximum verification attempts reached. Request a new code."
            );
        }
        // Verify the submitted code again
        if (!passwordEncoder.matches(
                request.getCode(), reset.getVerificationCode())) {

            reset.incrementAttempts();
            passwordResetRepository.save(reset);

            throw new IllegalArgumentException(
                "Incorrect verification code."
            );
        }

        // Check that the new password is not empty
        if (request.getNewPassword() == null ||
                request.getNewPassword().isBlank()) {
            throw new IllegalArgumentException(
                "New password cannot be empty."
            );
        }

        // Hash the new password
        String hashedPassword = passwordEncoder.encode(
            request.getNewPassword()
        );

        // Update the customer's password
        account.updatePassword(hashedPassword);
        accountRepository.save(account);


        // Reset the password
        reset.markAsUsed();
        passwordResetRepository.save(reset);

    }


}