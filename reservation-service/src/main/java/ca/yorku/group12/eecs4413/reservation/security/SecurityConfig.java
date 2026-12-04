package ca.yorku.group12.eecs4413.reservation.security;

import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

	   @Bean
	    SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService) throws Exception {
	        http.csrf(csrf -> csrf.disable())
	            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
	            .authorizeHttpRequests(a -> a
	                .requestMatchers(HttpMethod.GET, "/api/reservations/machine/*/schedule").permitAll()
	                .requestMatchers("/internal/**").permitAll()   // gated by X-Internal-Key in the controller
	                .requestMatchers("/api/reservations/all").hasRole("ADMIN")
	                .anyRequest().authenticated())
	            .exceptionHandling(e -> e
	                .authenticationEntryPoint((req, res, ex) ->
	                    writeError(res, 401, "UNAUTHORIZED", "Missing, invalid, or expired token"))
	                .accessDeniedHandler((req, res, ex) ->
	                    writeError(res, 403, "FORBIDDEN", "Access denied")))
	            .addFilterBefore(new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class);
	        return http.build();
	    }

	    private static void writeError(HttpServletResponse res, int status, String error, String message)
	            throws IOException {
	        res.setStatus(status);
	        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
	        res.getWriter().write("{\"error\":\"" + error + "\",\"message\":\"" + message + "\"}");
	    }
}
