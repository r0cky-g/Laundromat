package ca.yorku.group12.eecs4413.apigateway.security;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Reads "Authorization: Bearer <token>" and, if valid, logs the caller in for this request. */
public class JwtAuthFilter extends OncePerRequestFilter {

	private final JwtService jwt;
    private final AccountAccessClient accounts;

	public JwtAuthFilter(JwtService jwt, AccountAccessClient accounts) {
		this.jwt = jwt;
        this.accounts = accounts;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String header = request.getHeader("Authorization");
		if (header != null && header.startsWith("Bearer ")) {
			try {
				Claims claims = jwt.parse(header.substring(7));
				Object role = claims.get("role");
				String authority = "ROLE_" + (role == null ? "NONE" : role.toString().toUpperCase());
				var auth = new UsernamePasswordAuthenticationToken(
						claims.getSubject(), null, List.of(new SimpleGrantedAuthority(authority)));
                // Reject signed tokens when the account has been deactivated.
                if (accounts.isActive(header)) {
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
			} catch (Exception e) {
				SecurityContextHolder.clearContext(); // invalid or expired token: treated as not logged in (401)
			}
		}
		chain.doFilter(request, response);
	}
}
