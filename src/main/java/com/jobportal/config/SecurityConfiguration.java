package com.jobportal.config;

import com.jobportal.exception.CustomAccessDeniedHandler;
import com.jobportal.exception.CustomAuthenticationEntryPoint;
import org.springframework.security.config.Customizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.beans.factory.annotation.Autowired;

@Configuration
@EnableWebSecurity
public class SecurityConfiguration {
    @Autowired
    private CustomAuthenticationEntryPoint customAuthenticationEntryPoint;
    
    @Autowired
    private CustomAccessDeniedHandler customAccessDeniedHandler;
    // Dedicated filter chain for H2 console with highest priority
    // H2 console is restricted to localhost only for security
    @Bean
    @Order(1)
    @Profile("!prod")  // Only enable in non-production profiles
    public SecurityFilterChain h2ConsoleSecurityFilterChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher((request) -> {
                String uri = request.getRequestURI();
                if (uri.startsWith("/h2-console")) {
                    String remoteAddr = request.getRemoteAddr();
                    if (remoteAddr == null) {
                        return false;
                    }
                    // Exact string comparison only - no pattern matching
                    return remoteAddr.equals("127.0.0.1") || 
                           remoteAddr.equals("::1") || 
                           remoteAddr.equals("0:0:0:0:0:0:0:1") ||
                           remoteAddr.equals("::ffff:127.0.0.1");
                }
                return false;
            })
            .authorizeHttpRequests(authz -> authz
                .requestMatchers("/h2-console/**").permitAll()
                .anyRequest().denyAll()
            )
            .csrf(csrf -> csrf.disable())
            .headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin));
        return http.build();
    }

    // Main security filter chain for the rest
    @Bean
    @Order(2)
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(Customizer.withDefaults())
            .csrf(csrf -> csrf.disable())
            .headers(headers -> headers
                // Prevent clickjacking
                .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
                // Prevent MIME type sniffing
                .contentTypeOptions(contentTypeOptions -> {})
                // Enable HSTS (HTTP Strict Transport Security)
                .httpStrictTransportSecurity(hsts -> {
                    hsts.maxAgeInSeconds(31536000); // 1 year
                    hsts.includeSubDomains(true);
                })
            )
            .authorizeHttpRequests(authorizeRequests ->
                authorizeRequests
                    // Public endpoints
                    .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/users").permitAll()
                    .requestMatchers("/api/auth/**").permitAll()
                    .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/jobs").permitAll()
                    .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/jobs/**").permitAll()
                    // All other endpoints require authentication
                    .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter(), UsernamePasswordAuthenticationFilter.class)
            .exceptionHandling(exceptionHandling -> exceptionHandling
                .authenticationEntryPoint(customAuthenticationEntryPoint)
                .accessDeniedHandler(customAccessDeniedHandler)
            )
            .formLogin(formLogin -> formLogin.disable())
            .httpBasic(httpBasic -> httpBasic.disable())
            .logout(logout -> logout.permitAll());
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public JwtAuthenticationFilter jwtAuthenticationFilter() {
        return new JwtAuthenticationFilter();
    }

    @Bean
    @Primary
    public UserDetailsService userDetailsService() {
        return new CustomUserDetailsService();
    }
}