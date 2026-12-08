
package ca.yorku.group12.eecs4413.account;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import ca.yorku.group12.eecs4413.account.dto.AccountResponse;
import ca.yorku.group12.eecs4413.account.entity.Account;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;
import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.repository.AccountRepository;
import ca.yorku.group12.eecs4413.account.service.LoginTokenService;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

class LoginTokenServiceTests {

    private static final String SECRET =
            "ThisIsATestSecretKeyThatIsAtLeast32BytesLong!";

    private final AccountRepository accounts = mock(AccountRepository.class);

    private LoginTokenService tokens;

    private Account customer;

    @BeforeEach
    void setUp() {
        tokens = new LoginTokenService(SECRET, accounts);

        customer = new Account(
                "Test",
                "Customer",
                "customer@example.com",
                "hashedPassword",
                Role.CUSTOMER,
                AccountStatus.ACTIVE
        );

        when(accounts.findById(1001L)).thenReturn(Optional.of(customer));
    }

    private AccountResponse customerResponse() {
        return new AccountResponse(
                1001L,
                "Test",
                "Customer",
                "customer@example.com",
                Role.CUSTOMER,
                AccountStatus.ACTIVE,
                null
        );
    }

    // -------- TOKEN GENERATION --------

    @Test
    void issueGeneratesValidToken() {
        String token = tokens.issue(customerResponse());

        assertNotNull(token);
        assertFalse(token.isBlank());

        long accountId = tokens.requireActiveAccount(
                "Bearer " + token,
                null
        );

        assertEquals(1001L, accountId);
    }

    // -------- TOKEN VALIDATION --------

    @Test
    void rejectMissingToken() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tokens.requireActiveAccount(null, null)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }

    @Test
    void rejectInvalidToken() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tokens.requireActiveAccount("Bearer invalid-token", null)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }

    @Test
    void rejectExpiredToken() {
        var key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

        String expiredToken = Jwts.builder()
                .subject("1001")
                .claim("role", "CUSTOMER")
                .issuedAt(Date.from(Instant.now().minusSeconds(7200)))
                .expiration(Date.from(Instant.now().minusSeconds(3600)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tokens.requireActiveAccount(
                        "Bearer " + expiredToken,
                        null
                )
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }

    // -------- ACCOUNT STATUS VALIDATION --------

    @Test
    void rejectTokenForDeactivatedAccount() {
        customer.deactivate();

        String token = tokens.issue(customerResponse());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tokens.requireActiveAccount("Bearer " + token, null)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void rejectTokenForPendingAccount() {
        customer.pending();

        String token = tokens.issue(customerResponse());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tokens.requireActiveAccount("Bearer " + token, null)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    // -------- ROLE AUTHORIZATION --------

    @Test
    void rejectCustomerAccessToAdminOperation() {
        String token = tokens.issue(customerResponse());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tokens.requireActiveAccount(
                        "Bearer " + token,
                        Role.ADMIN
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void rejectTokenWhenDatabaseRoleDoesNotMatchTokenRole() {
        Account admin = new Account(
                "System",
                "Administrator",
                "admin@example.com",
                "hashedPassword",
                Role.ADMIN,
                AccountStatus.ACTIVE
        );

        when(accounts.findById(1001L)).thenReturn(Optional.of(admin));

        String token = tokens.issue(customerResponse());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tokens.requireActiveAccount("Bearer " + token, null)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }
}
