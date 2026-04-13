package com.codex.venuebooking.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
// Declares which URLs are public and which are restricted per role.
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(authorize -> authorize
                // Public pages: landing, login, static assets, and room browsing.
                .requestMatchers("/", "/login", "/css/**", "/h2-console/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/rooms", "/rooms/**").permitAll()
                // Customer actions: reserve and manage personal bookings.
                .requestMatchers(HttpMethod.POST, "/rooms/*/reserve").hasRole("CUSTOMER")
                .requestMatchers("/reservations/**").hasRole("CUSTOMER")
                // Admin scope is split between branch-level and platform-level roles.
                .requestMatchers("/admin/**").hasRole("BRANCH_ADMIN")
                .requestMatchers("/ops/**").hasRole("OPERATOR")
                .anyRequest().authenticated())
            .formLogin(form -> form
                // Use the app's own login page instead of Spring's generated one.
                .loginPage("/login")
                .failureUrl("/login?error")
                .defaultSuccessUrl("/", true)
                .permitAll())
            .logout(logout -> logout
                .logoutSuccessUrl("/")
                .permitAll())
            .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
            .csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**"))
            .httpBasic(Customizer.withDefaults());

        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        // app_user.password_hash values are stored as BCrypt hashes.
        return new BCryptPasswordEncoder();
    }
}
