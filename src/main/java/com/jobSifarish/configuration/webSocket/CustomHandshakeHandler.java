package com.jobSifarish.configuration.webSocket;

import java.security.Principal;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

import com.jobSifarish.util.JwtUtils;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Custom handshake handler to authenticate WebSocket connection
 * by reading the JWT token parameter (?token=... or ?access_token=... or Authorization header)
 * and assigning a StompPrincipal with the user's email.
 */
@Component
public class CustomHandshakeHandler extends DefaultHandshakeHandler {

	private static final Logger logger = LoggerFactory.getLogger(CustomHandshakeHandler.class);

	@Autowired
	private JwtUtils jwtUtils;

	@Override
	protected Principal determineUser(ServerHttpRequest request, WebSocketHandler wsHandler,
			Map<String, Object> attributes) {
		if (request instanceof ServletServerHttpRequest) {
			ServletServerHttpRequest servletServerRequest = (ServletServerHttpRequest) request;
			HttpServletRequest servletRequest = servletServerRequest.getServletRequest();

			String token = servletRequest.getParameter("token");
			if (token == null || token.isBlank()) {
				token = servletRequest.getParameter("access_token");
			}
			if (token == null || token.isBlank()) {
				String authHeader = servletRequest.getHeader("Authorization");
				if (authHeader != null && authHeader.startsWith("Bearer ")) {
					token = authHeader.substring(7).trim();
				}
			}

			if (token != null && !token.isBlank()) {
				try {
					String username = jwtUtils.getUsernameFromToken(token);
					if (username != null && !jwtUtils.isTokenExpired(token)) {
						logger.info("WebSocket authenticated successfully for user: {}", username);
						return new StompPrincipal(username);
					} else {
						logger.warn("WebSocket handshake token is expired or invalid for user: {}", username);
					}
				} catch (Exception e) {
					logger.error("Invalid JWT during WebSocket handshake: {}", e.getMessage());
				}
			}
		}

		logger.warn("Unauthenticated WebSocket handshake attempt");
		return null;
	}
}
