package ca.yorku.group12.eecs4413.account.controller;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import ca.yorku.group12.eecs4413.account.dto.AccountResponse;
import ca.yorku.group12.eecs4413.account.dto.RegisterRequest;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;
import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.service.AccountService;
import ca.yorku.group12.eecs4413.account.service.AccountService.ProfileUpdate;
import ca.yorku.group12.eecs4413.account.service.AuthService;
import ca.yorku.group12.eecs4413.account.service.AuthService.EmailAlreadyRegisteredException;
import ca.yorku.group12.eecs4413.account.service.LoginTokenService;

@RestController
@RequestMapping("/api/admin/accounts")
public class AdminAccountController {
    private final AccountService accounts;
    private final LoginTokenService tokens;
    private final AuthService auth;

    public AdminAccountController(AccountService accounts, LoginTokenService tokens, AuthService auth) {
        this.accounts = accounts;
        this.tokens = tokens;
        this.auth = auth;
    }

    // Only administrators can view customer accounts.
    @GetMapping
    public List<AccountResponse> listCustomers(@RequestHeader(value = "Authorization", required = false) String token) {
        tokens.requireActiveAccount(token, Role.ADMIN);
        return accounts.getAllCustomers();
    }

    @GetMapping("/{id}")
    public AccountResponse getCustomer(@RequestHeader(value = "Authorization", required = false) String token,
            @PathVariable long id) {
        tokens.requireActiveAccount(token, Role.ADMIN);
        return accounts.getCustomerById(id);
    }

    // Only an existing administrator can create a new administrator.
    @PostMapping
    public ResponseEntity<AccountResponse> addAdministrator(
            @RequestHeader(value = "Authorization", required = false) String token, @RequestBody RegisterRequest request) {
        tokens.requireActiveAccount(token, Role.ADMIN);
        return ResponseEntity.status(HttpStatus.CREATED).body(auth.registerAdministrator(request));
    }

    @PatchMapping("/{id}")
    public AccountResponse editCustomer(@RequestHeader(value = "Authorization", required = false) String token,
            @PathVariable long id, @RequestBody ProfileUpdate details) {
        tokens.requireActiveAccount(token, Role.ADMIN);
        return accounts.updateCustomerProfile(id, details);
    }

    // Approve reactivation or deactivate a customer account.
    @PatchMapping("/{id}/status")
    public AccountResponse changeStatus(@RequestHeader(value = "Authorization", required = false) String token,
            @PathVariable long id, @RequestBody StatusUpdate request) {
        tokens.requireActiveAccount(token, Role.ADMIN);
        if (request.status() == AccountStatus.ACTIVE) return accounts.activateAccount(id);
        if (request.status() == AccountStatus.DEACTIVATED) return accounts.deactivateAccount(id);
        throw new IllegalArgumentException("Select an active or deactivated status.");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<AccountController.ApiError> badInput(IllegalArgumentException error) {
        return ResponseEntity.badRequest().body(new AccountController.ApiError(error.getMessage()));
    }

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ResponseEntity<AccountController.ApiError> duplicate(EmailAlreadyRegisteredException error) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new AccountController.ApiError(error.getMessage()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<AccountController.ApiError> statusError(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(new AccountController.ApiError(error.getReason()));
    }

    public record StatusUpdate(AccountStatus status) {}
}
