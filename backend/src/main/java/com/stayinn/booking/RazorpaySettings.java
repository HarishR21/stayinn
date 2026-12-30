package com.stayinn.booking;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
final class RazorpaySettings {
    final String key;
    final String secret;

    RazorpaySettings(@Value("${RAZORPAY_KEY_ID:}") String key,
                     @Value("${RAZORPAY_KEY_SECRET:}") String secret) {
        if (!(key.isEmpty() && secret.isEmpty()) && (!key.matches("rzp_test_[A-Za-z0-9]+") || secret.isBlank()))
            throw new IllegalArgumentException("Configure both Razorpay test credentials or neither");
        this.key=key;
        this.secret=secret;
    }

    boolean enabled() { return !key.isEmpty(); }
}
