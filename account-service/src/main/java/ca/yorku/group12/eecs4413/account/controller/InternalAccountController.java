package ca.yorku.group12.eecs4413.account.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ca.yorku.group12.eecs4413.account.repository.AccountRepository;
import ca.yorku.group12.eecs4413.account.service.LoginTokenService;

@RestController
@RequestMapping("/internal/accounts")
public class InternalAccountController {
    private final AccountRepository accounts;
    private final String internalKey;
    private final LoginTokenService tokens;

    public InternalAccountController(AccountRepository accounts, LoginTokenService tokens,
            @Value("${internal.reserve.api-key}") String internalKey) {
        this.accounts = accounts;
        this.tokens = tokens;
        this.internalKey = internalKey;
    }

    // Let Gateway check whether the account behind a token is still active.
    @GetMapping("/access")
    public ResponseEntity<Void> checkAccess(@RequestHeader(value = "Authorization", required = false) String token) {
        tokens.requireActiveAccount(token, null);
        return ResponseEntity.noContent().build();
    }

    // Let authorized services look up a registered email.
    @GetMapping("/{accountId}")
    public ResponseEntity<AccountContact> getContact(@PathVariable Long accountId,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (key == null || internalKey.isBlank() || !MessageDigest.isEqual(
                key.getBytes(StandardCharsets.UTF_8), internalKey.getBytes(StandardCharsets.UTF_8))) {
            return ResponseEntity.status(403).build();
        }
        return ResponseEntity.of(accounts.findById(accountId).map(account -> new AccountContact(account.getEmail())));
    }

    public record AccountContact(String email) {}
}
