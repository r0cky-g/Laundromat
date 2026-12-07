package ca.yorku.group12.eecs4413.account.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;

import ca.yorku.group12.eecs4413.account.dto.RegisterRequest;
import ca.yorku.group12.eecs4413.account.dto.ResetPasswordRequest;
import ca.yorku.group12.eecs4413.account.dto.LoginRequest;
import ca.yorku.group12.eecs4413.account.dto.AccountResponse;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

import ca.yorku.group12.eecs4413.account.entity.AccountStatus;
import ca.yorku.group12.eecs4413.account.service.AccountService;
import ca.yorku.group12.eecs4413.account.service.AuthService;
import ca.yorku.group12.eecs4413.account.service.AuthService.InactiveAccountException;
import ca.yorku.group12.eecs4413.account.service.AuthService.EmailAlreadyRegisteredException;
import ca.yorku.group12.eecs4413.account.service.LoginTokenService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private static final Logger LOG = LoggerFactory.getLogger(AuthController.class);
    private final AuthService authService;

    private final LoginTokenService tokens;
    private final AccountService accounts;

    public AuthController(AuthService authService, LoginTokenService tokens, AccountService accounts) {
        this.authService = authService;
        this.tokens = tokens;
        this.accounts = accounts;
    }


    // Customer registration
    @PostMapping("/register")
    public ResponseEntity<AccountResponse> register(@RequestBody RegisterRequest request) {
        try {
            AccountResponse response = authService.registerCustomer(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(null);
        }

    }

    // Account sign-in
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest request) {
        try {
            AccountResponse account = authService.login(request);
            return ResponseEntity.ok(new LoginResponse(tokens.issue(account), account));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(null);
        }

    }

    // Check the customer's credentials before requesting reactivation.
    @PostMapping("/activation-request")
    public ResponseEntity<Void> requestActivation(@RequestBody LoginRequest request) {
        accounts.requestReactivation(request);
        return ResponseEntity.accepted().build();
    }

    @ExceptionHandler(InactiveAccountException.class)
    public ResponseEntity<RegistrationError> inactiveAccount(InactiveAccountException error) {
        boolean pending = error.status() == AccountStatus.PENDING_ACTIVATION;
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new RegistrationError(
                pending ? "ACTIVATION_PENDING" : "ACCOUNT_DEACTIVATED",
                pending ? "Your activation request is awaiting administrator approval."
                        : "Your account is deactivated. You can request reactivation."));
    }

    // Return the same response whether or not the account exists.
    @PostMapping("/password-reset/request")
    public ResponseEntity<Void> requestPasswordReset(@RequestBody PasswordResetCodeRequest request) {
        if (request.accountId() == null || request.accountId() <= 0) {
            return ResponseEntity.badRequest().build();
        }

        try {
            authService.requestPasswordReset(request.accountId());
        } catch (RestClientException error) {
            LOG.warn("Could not send password reset email: {}", error.getClass().getSimpleName());
        }
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/password-reset/verify")
    public ResponseEntity<PasswordResetVerification> verifyPasswordReset(@RequestBody PasswordResetVerificationRequest request) {
        try {
            String token = authService.verifyPasswordReset(request.accountId(), request.code());
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(new PasswordResetVerification(token));
        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/password-reset/confirm")
    public ResponseEntity<Void> confirmPasswordReset(@RequestBody ResetPasswordRequest request) {
        try {
            authService.resetPassword(request);
            return ResponseEntity.noContent().build();
        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest().build();
        }
    }

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ResponseEntity<RegistrationError> emailAlreadyRegistered(EmailAlreadyRegisteredException error) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new RegistrationError("EMAIL_ALREADY_REGISTERED", error.getMessage()));
    }

    public record RegistrationError(String code, String message) {}

    public record LoginResponse(String token, @JsonUnwrapped AccountResponse account) {}

    public record PasswordResetCodeRequest(Long accountId) {}

    public record PasswordResetVerificationRequest(Long accountId, String code) {}

    public record PasswordResetVerification(String resetToken) {}
}
