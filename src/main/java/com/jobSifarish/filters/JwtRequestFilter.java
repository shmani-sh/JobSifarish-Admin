package com.jobSifarish.filters;

import com.jobSifarish.admin.service.AdminUserDetailsService;
import com.jobSifarish.security.AdminUserDetails;
import com.jobSifarish.security.CurrentAdmin;
import com.jobSifarish.util.JwtUtils;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Authenticates requests carrying an admin-scoped JWT against {@code public.admin_user_model}.
 * The admin record (role, active, blocked, deleted, tokenVersion) is re-read on every request, so blocking,
 * demoting, logging out, or changing password invalidates active tokens immediately.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtRequestFilter extends OncePerRequestFilter {

	private final JwtUtils jwtUtils;
	private final AdminUserDetailsService adminUserDetailsService;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {

		String header = request.getHeader("Authorization");
		if (header != null && header.startsWith("Bearer ")
				&& SecurityContextHolder.getContext().getAuthentication() == null) {
			String jwt = header.substring(7);
			try {
				Claims claims = jwtUtils.parseClaims(jwt);
				if (!jwtUtils.isAdminToken(claims)) {
					log.warn("Rejected non-admin token on {}", request.getRequestURI());
				} else {
					var userDetails = adminUserDetailsService.loadUserByUsername(claims.getSubject());
					Long tokenVersion = jwtUtils.getTokenVersion(claims);
					if (userDetails instanceof AdminUserDetails adminDetails
							&& (tokenVersion == null || tokenVersion != adminDetails.getAdminUserModel().getTokenVersion())) {
						log.warn("Rejected revoked/stale JWT (tokenVersion mismatch) for {}", claims.getSubject());
					} else if (CurrentAdmin.isStaff(userDetails)) {
						var authentication = new UsernamePasswordAuthenticationToken(
								userDetails, null, userDetails.getAuthorities());
						authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
						SecurityContextHolder.getContext().setAuthentication(authentication);
					} else {
						log.warn("Rejected token of non-staff account {}", claims.getSubject());
					}
				}
			} catch (ExpiredJwtException e) {
				request.setAttribute("expired", "Access token expired");
			} catch (JwtException | IllegalArgumentException e) {
				log.warn("Invalid JWT on {}: {}", request.getRequestURI(), e.getMessage());
			} catch (RuntimeException e) {
				// unknown / blocked / deleted / inactive account -> stay anonymous, entry point returns 401
				log.warn("JWT account rejected on {}: {}", request.getRequestURI(), e.getMessage());
			}
		}
		filterChain.doFilter(request, response);
	}
}
