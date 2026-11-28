package com.jobSifarish.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.razorpay.RazorpayClient;
@Configuration
public class RazorpayConfig {

    @Value("${razorpay.keyId}")
    private String keyId;

    @Value("${razorpay.keySecret}")
    private String keySecret;

    @Bean
    public RazorpayClient razorpayClient() {
    	try {
    		RazorpayClient r = new RazorpayClient(keyId, keySecret);
    		System.out.println("----------------------------------"+r);
    		return r;
    	}catch (Exception e) {
    		e.printStackTrace();
		}
		return null;
		
    }
}
