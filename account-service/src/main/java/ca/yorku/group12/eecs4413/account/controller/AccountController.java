package ca.yorku.group12.eecs4413.account.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import ca.yorku.group12.eecs4413.account.dto.AccountResponse;
import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.service.AccountService;
import ca.yorku.group12.eecs4413.account.service.AccountService.ProfileUpdate;
import ca.yorku.group12.eecs4413.account.service.LoginTokenService;

@RestController
@RequestMapping("/api/accounts/me")
public class AccountController {
    private final AccountService accounts;
    private final LoginTokenService tokens;

    public AccountController(AccountService accounts, LoginTokenService tokens) {
        this.accounts = accounts;
        this.tokens = tokens;
    }

    // Use the signed-in account from the token for profile requests.
    @GetMapping
    public AccountResponse getProfile(@RequestHeader(value = "Authorization", required = false) String token) {
        return accounts.getMyAccount(tokens.requireActiveAccount(token, null));
    }

    @PutMapping
    public AccountResponse updateProfile(@RequestHeader(value = "Authorization", required = false) String token,
            @RequestBody ProfileUpdate details) {
        return accounts.updateMyProfile(tokens.requireActiveAccount(token, null), details);
    }

    // Let customers deactivate their own accounts.
    @PostMapping("/deactivate")
    public AccountResponse deactivate(@RequestHeader(value = "Authorization", required = false) String token) {
        return accounts.deactivateAccount(tokens.requireActiveAccount(token, Role.CUSTOMER));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> badInput(IllegalArgumentException error) {
        return ResponseEntity.badRequest().body(new ApiError(error.getMessage()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> statusError(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(new ApiError(error.getReason()));
    }

    public record ApiError(String message) {}
}
