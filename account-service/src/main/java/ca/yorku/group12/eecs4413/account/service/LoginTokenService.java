package ca.yorku.group12.eecs4413.account.service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import ca.yorku.group12.eecs4413.account.dto.AccountResponse;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;
import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.repository.AccountRepository;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Service
public class LoginTokenService {
    private final SecretKey key;
    private final JwtParser parser;
    private final AccountRepository accounts;

    public LoginTokenService(@Value("${jwt.secret}") String secret, AccountRepository accounts) {
        this.accounts = accounts;
        key = secret.isBlank() ? null : Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        parser = key == null ? null : Jwts.parser().verifyWith(key).build();
    }

    // Check the token and make sure the account is still allowed to sign in.
    public long requireActiveAccount(String authorization, Role requiredRole) {
        if (parser == null || authorization == null || !authorization.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        try {
            var claims = parser.parseSignedClaims(authorization.substring(7)).getPayload();
            if (claims.getExpiration() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
            long accountId = Long.parseLong(claims.getSubject());
            var account = accounts.findById(accountId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
            if (account.getStatus() != AccountStatus.ACTIVE || !account.getRole().name().equals(claims.get("role"))
                    || (requiredRole != null && account.getRole() != requiredRole)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }
            return accountId;
        } catch (JwtException | IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
    }

    // Give the signed-in account a token that expires in one hour.
    public String issue(AccountResponse account) {
        if (key == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Login is not configured.");
        }
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(account.getAccountId().toString())
                .claim("role", account.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofHours(1))))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }
}
