package com.jobSifarish.configuration.webSocket;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

	@Autowired
	private CustomHandshakeHandler customHandshakeHandler;

	@Override
	public void configureMessageBroker(MessageBrokerRegistry config) {
		// Enable broker for personal queues (/queue) and broadcast topics (/topic)
		config.enableSimpleBroker("/queue", "/topic");
		// Prefix for messages destined for @MessageMapping controller methods
		config.setApplicationDestinationPrefixes("/app");
		// Prefix used for user-specific queues (e.g. /user/{username}/queue/messages)
		config.setUserDestinationPrefix("/user");
	}

	@Override
	public void registerStompEndpoints(StompEndpointRegistry registry) {
		// Direct WebSocket endpoint
		registry.addEndpoint("/jobsifarish/ws")
				.setHandshakeHandler(customHandshakeHandler)
				.setAllowedOriginPatterns("*");

		// SockJS fallback endpoint
		registry.addEndpoint("/jobsifarish/ws")
				.setHandshakeHandler(customHandshakeHandler)
				.setAllowedOriginPatterns("*")
				.withSockJS();
	}
}
