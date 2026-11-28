package com.jobSifarish.filters;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.jobSifarish.user.service.MyUserDetailService;
import com.jobSifarish.util.JwtUtils;

import io.jsonwebtoken.ExpiredJwtException;

@Component
@Slf4j
public class JwtRequestFilter extends OncePerRequestFilter {
	@Autowired
	private JwtUtils jwtUtils;

	@Autowired
	private MyUserDetailService user;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {

		String requestPath = request.getRequestURI();
		if (StringUtils.isNotEmpty(requestPath)
				&& (requestPath.startsWith("/jobsifarish/ws")
				|| requestPath.startsWith("/ws")
				|| requestPath.startsWith("/v3/api-docs")
				|| requestPath.startsWith("/swagger-ui")
				|| requestPath.startsWith("/webjars")
				|| requestPath.equals("/error"))) {
			filterChain.doFilter(request, response);
			return;
		}

		final String authorizationHadder = request.getHeader("Authorization");
		String userName = null;
		String jwt = null;
		if (authorizationHadder != null && authorizationHadder.startsWith("Bearer ")) {
			try {
				jwt = authorizationHadder.substring(7);
				userName = jwtUtils.getUsernameFromToken(jwt);

				if (userName != null && SecurityContextHolder.getContext().getAuthentication() == null) {
					UserDetails userDetails = this.user.loadUserByUsername(userName);
					if (jwtUtils.validateToken(jwt, userDetails)) {
						UsernamePasswordAuthenticationToken usernamePasswordAuthenticationToken = new UsernamePasswordAuthenticationToken(
								userDetails, null, userDetails.getAuthorities());
						usernamePasswordAuthenticationToken
								.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
						SecurityContextHolder.getContext().setAuthentication(usernamePasswordAuthenticationToken);
					}
				}
			} catch (ExpiredJwtException exception) {
				log.warn("JWT token has expired: {}", exception.getMessage());
				request.setAttribute("expired", exception.getMessage());
			} catch (UsernameNotFoundException e) {
				log.warn("User not found from JWT token: {}", e.getMessage());
			} catch (Exception exception) {
				log.error("Error processing JWT token: {}", exception.getMessage());
			}
		}
		filterChain.doFilter(request, response);
	}

}
