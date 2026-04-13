package com.codex.venuebooking;

import com.codex.venuebooking.config.BookingPolicyProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(BookingPolicyProperties.class)
// Boots the web application and binds booking policy values from configuration.
public class VenueBookingApplication {

    public static void main(String[] args) {
        SpringApplication.run(VenueBookingApplication.class, args);
    }
}
