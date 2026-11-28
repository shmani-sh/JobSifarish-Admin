package com.jobSifarish.configuration.cors;

//@Configuration
public class WebSocketCorsConfiguration {

//	@Bean
//	public CorsConfigurationSource corsConfigurationSource() {
//		CorsConfiguration config = new CorsConfiguration();
//		// Allow credentials (required for SockJS XHR with credentials)
//		config.setAllowCredentials(true);
//
//		// Use patterns (wildcards) instead of "*"
//		config.setAllowedOrigins(Arrays.asList("http://localhost:*", "http://127.0.0.1:*", "http://103.61.225.224:*",
//				"http://jobsifarish.in", "https://jobsifarish.in"));
//
//		config.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS"));
//		config.setAllowedHeaders(Arrays.asList("*"));
//		config.setExposedHeaders(Arrays.asList("Authorization", "Content-Type", "X-Requested-With"));
//
//		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
//		// apply to all REST endpoints
//		source.registerCorsConfiguration("/**", config);
//		return source;
//	}

//	@Bean
//	@ConditionalOnMissingBean(CorsConfigurationSource.class)
//	public CorsConfigurationSource corsConfigurationSource() {
//		CorsConfiguration config = new CorsConfiguration();
//
//		// required for SockJS (it makes credentialed XHR requests)
//		config.setAllowCredentials(true);
//
//		// Use patterns (wildcards allowed). Do NOT set "*".
//		config.setAllowedOrigins(Arrays.asList("http://localhost:*", "http://127.0.0.1:*", "http://103.61.225.224:*",
//				"http://jobsifarish.in", "https://jobsifarish.in", "https://*.jobsifarish.com"));
//
//		config.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS"));
//		config.setAllowedHeaders(Arrays.asList("*"));
//		config.setExposedHeaders(Arrays.asList("Authorization", "Content-Type", "X-Requested-With"));
//
//		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
//		// apply to all REST endpoints
//		source.registerCorsConfiguration("/**", config);
//		return source;
//	}
}
