package com.ahd.backend.carcontracts.config;

import com.ahd.backend.carcontracts.appuser.services.AppUserDetailsService;
import com.ahd.backend.carcontracts.appuser.repository.SecuredEndpointRepository;
import com.ahd.backend.carcontracts.config.jwt.JwtAuthenticationFilter;
import com.ahd.backend.carcontracts.config.jwt.JwtTokenProvider;
import com.ahd.backend.carcontracts.config.jwt.TokenBlacklistService; // ADD THIS IMPORT
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;


@Configuration
@EnableMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    private final AppUserDetailsService uds;
    private final JwtTokenProvider jwtProvider;
    private final TokenBlacklistService tokenBlacklistService; // ADD THIS
    private final SecuredEndpointRepository endpointRepo;
    @Value("${application.api.base-path}")
    private String apiBasePath;


    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> {})
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authorizeHttpRequests(authorize -> {
                    authorize.requestMatchers(apiBasePath + "/auth/**").permitAll();
                    endpointRepo.findAll().forEach(ep ->
                            authorize.requestMatchers(
                                    HttpMethod.valueOf(ep.getHttpMethod()),
                                    ep.getPattern()
                            ).hasRole(ep.getRole().getName().substring(5))
                    );
                    authorize.anyRequest().authenticated();
                })
                .addFilterBefore(
                        new JwtAuthenticationFilter(jwtProvider, uds, tokenBlacklistService), // ADD THE 3RD PARAMETER
                        UsernamePasswordAuthenticationFilter.class
                );
        return http.build();
    }

    // browsers on other sites may no longer call the API; native apps send no Origin and are unaffected
    @org.springframework.beans.factory.annotation.Value("${cors.allowed-origins:https://iqcaradmin.com,https://www.iqcaradmin.com,https://devroot.online,http://localhost:[*],http://127.0.0.1:[*]}")
    private List<String> allowedOrigins;

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(allowedOrigins);
        config.setAllowedMethods(List.of("GET","POST","PUT","DELETE","PATCH","OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(false);               // auth is a Bearer header, no cookies
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration cfg) throws Exception {
        return cfg.getAuthenticationManager();
    }

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}