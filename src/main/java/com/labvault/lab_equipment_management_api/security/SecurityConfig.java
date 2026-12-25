package com.labvault.lab_equipment_management_api.security;

import java.util.Collection;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

import com.labvault.lab_equipment_management_api.repository.UserRepository;
import com.labvault.lab_equipment_management_api.security.domain.UserPrincipal;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

        private final ApiAuthenticationEntryPoint authenticationEntryPoint;
        private final ApiAccessDeniedHandler accessDeniedHandler;

        public SecurityConfig(
                        ApiAuthenticationEntryPoint authenticationEntryPoint,
                        ApiAccessDeniedHandler accessDeniedHandler) {
                this.authenticationEntryPoint = authenticationEntryPoint;
                this.accessDeniedHandler = accessDeniedHandler;
        }

        @Bean
        AuthenticationProvider authenticationProvider(
                        UserDetailsService userDetailsService,
                        PasswordEncoder passwordEncoder) {
                DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
                provider.setPasswordEncoder(passwordEncoder);
                return provider;
        }

        @Bean
        AuthenticationManager authenticationManager(
                        AuthenticationConfiguration configuration) throws Exception {
                return configuration.getAuthenticationManager();
        }

        @Bean
        Converter<Jwt, ? extends org.springframework.security.authentication.AbstractAuthenticationToken> jwtAuthenticationConverter(
                        UserRepository userRepository) {
                return jwt -> {
                        Long userId;
                        try {
                                userId = Long.valueOf(jwt.getSubject());
                        } catch (RuntimeException exception) {
                                throw new org.springframework.security.oauth2.core.OAuth2AuthenticationException(
                                                "Invalid token subject");
                        }

                        UserPrincipal principal = userRepository.findById(userId)
                                        .map(UserPrincipal::from)
                                        .orElseThrow(() -> new org.springframework.security.oauth2.core.OAuth2AuthenticationException(
                                                        "Account is unavailable"));

                        if (!principal.isEnabled() || !principal.isAccountNonLocked()) {
                                throw new org.springframework.security.oauth2.core.OAuth2AuthenticationException(
                                                "Account is unavailable");
                        }

                        Collection<GrantedAuthority> authorities = principal.getAuthorities().stream()
                                        .map(authority -> (GrantedAuthority) new SimpleGrantedAuthority(
                                                        authority.getAuthority()))
                                        .toList();

                        return new JwtAuthenticationToken(jwt, authorities, principal.getUsername()) {
                                @Override
                                public Object getPrincipal() {
                                        return principal;
                                }
                        };
                };
        }

        @Bean
        SecurityFilterChain apiSecurityFilterChain(
                        HttpSecurity http,
                        AuthenticationProvider authenticationProvider,
                        JwtDecoder jwtDecoder,
                        Converter<Jwt, ? extends org.springframework.security.authentication.AbstractAuthenticationToken> jwtAuthenticationConverter)
                        throws Exception {

                http
                                .authenticationProvider(authenticationProvider)
                                .csrf(csrf -> csrf.disable())
                                .sessionManagement(session -> session
                                                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                                .requestCache(cache -> cache.disable())
                                .formLogin(form -> form.disable())
                                .httpBasic(basic -> basic.disable())
                                .exceptionHandling(exceptions -> exceptions
                                                .authenticationEntryPoint(authenticationEntryPoint)
                                                .accessDeniedHandler(accessDeniedHandler))
                                .authorizeHttpRequests(authorize -> authorize
                                                .requestMatchers(HttpMethod.POST, "/api/v1/users").permitAll()
                                                .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                                                .requestMatchers(
                                                                "/oauth2/authorization/**",
                                                                "/login/oauth2/code/**")
                                                .permitAll()
                                                .requestMatchers("/api/v1/health", "/api/v1/health/**").permitAll()

                                                .requestMatchers(HttpMethod.GET, "/api/v1/labs/**").authenticated()
                                                .requestMatchers(HttpMethod.GET, "/api/v1/equipment/**").authenticated()

                                                .requestMatchers(
                                                                HttpMethod.POST, "/api/v1/labs",
                                                                "/api/v1/equipment")
                                                .hasRole("ADMIN")
                                                .requestMatchers(
                                                                HttpMethod.PUT, "/api/v1/labs/**",
                                                                "/api/v1/equipment/**")
                                                .hasRole("ADMIN")
                                                .requestMatchers(
                                                                HttpMethod.PATCH, "/api/v1/labs/**",
                                                                "/api/v1/equipment/**")
                                                .hasRole("ADMIN")
                                                .requestMatchers(
                                                                HttpMethod.DELETE, "/api/v1/labs/**",
                                                                "/api/v1/equipment/**")
                                                .hasRole("ADMIN")

                                                .requestMatchers(HttpMethod.POST, "/api/v1/bookings")
                                                .hasAnyRole("USER", "ADMIN")
                                                .requestMatchers(HttpMethod.GET, "/api/v1/bookings/**").authenticated()
                                                .requestMatchers(HttpMethod.POST, "/api/v1/bookings/*/cancel")
                                                .authenticated()
                                                .requestMatchers(HttpMethod.POST, "/api/v1/bookings/*/approve")
                                                .hasRole("ADMIN")
                                                .requestMatchers(HttpMethod.POST, "/api/v1/bookings/*/reject")
                                                .hasRole("ADMIN")

                                                .requestMatchers("/api/v1/**").denyAll()
                                                .anyRequest().denyAll())
                                .oauth2ResourceServer(resourceServer -> resourceServer
                                                .jwt(jwt -> jwt
                                                                .decoder(jwtDecoder)
                                                                .jwtAuthenticationConverter(jwtAuthenticationConverter))
                                                .authenticationEntryPoint(authenticationEntryPoint)
                                                .accessDeniedHandler(accessDeniedHandler));

                return http.build();
        }
}