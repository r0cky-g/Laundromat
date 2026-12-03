package ca.yorku.group12.eecs4413.reservation.security;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Validates tokens issued by the Account Service.
 * Assumes: HS256 signature, subject = accountId (e.g. C1001), and a "role" claim (CUSTOMER or ADMIN).
 */
@Component
public class JwtService {

	private final SecretKey key;

	public JwtService(@Value("${jwt.secret}") String secret) {
		this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
	}

	public Claims parse(String token) {
		return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
	}
}
