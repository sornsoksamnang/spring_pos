package com.samang.pos.pos_system.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.samang.pos.pos_system.exception.ErrorRespone;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Configuration
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper objectMapper) throws Exception {
        http
                .csrf(csrf -> csrf.disable()) // stateless API with bearer tokens: no cookies to forge
                .cors(cors -> {})
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(h -> h.frameOptions(f -> f.sameOrigin())) // lets the dev H2 console render
                .authorizeHttpRequests(auth -> auth
                        // public: login, the cashier web app, API docs, dev console
                        .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                        // shopper accounts: sign up and in are public, the rest needs a shopper token
                        .requestMatchers(HttpMethod.POST, "/shop/account/register", "/shop/account/login").permitAll()
                        .requestMatchers("/shop/account/**").hasRole(JwtService.SHOPPER_ROLE)
                        // the public shop: browse, order for pickup, check an order by its code
                        .requestMatchers("/shop/**").permitAll()
                        // product photos are loaded by <img> tags, which can't send a token
                        .requestMatchers(HttpMethod.GET, "/products/*/image").permitAll()
                        .requestMatchers("/", "/index.html", "/app/**", "/favicon.ico", "/error").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/h2-console/**").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // admin only
                        .requestMatchers("/users/**", "/reports/**", "/exports/**", "/promotions/**", "/suppliers/**",
                                "/purchase-orders/**", "/expenses/**", "/activity/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/products/*/movements").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/sales/*/refunds", "/sales/*/refund-quote", "/sales/*/exchange", "/sales/*/void", "/orders/*/refund").hasRole("ADMIN")
                        // your own drawer first: "/shifts/*/close" would also match it
                        .requestMatchers(HttpMethod.POST, "/shifts/current/close").hasAnyRole("ADMIN", "CASHIER")
                        .requestMatchers(HttpMethod.POST, "/shifts/*/close").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/settings", "/customers/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/brands/**", "/models/**", "/products/**", "/colors/**", "/branches/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/branches/**", "/brands/**", "/models/**", "/products/**", "/colors/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/**").hasRole("ADMIN")

                        // staff signed in: browse catalogue, sell, see receipts, own account and shift, add customers.
                        // Named roles, not just "signed in", so a shopper's token never reaches staff data.
                        .anyRequest().hasAnyRole("ADMIN", "CASHIER"))
                .oauth2ResourceServer(o -> o
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint((req, res, e) ->
                                writeError(res, objectMapper, HttpStatus.UNAUTHORIZED, "Please log in"))
                        .accessDeniedHandler((req, res, e) ->
                                writeError(res, objectMapper, HttpStatus.FORBIDDEN, "You do not have permission to do this")))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) ->
                                writeError(res, objectMapper, HttpStatus.UNAUTHORIZED, "Please log in"))
                        .accessDeniedHandler((req, res, ex) ->
                                writeError(res, objectMapper, HttpStatus.FORBIDDEN, "You do not have permission to do this")));
        return http.build();
    }

    private static void writeError(jakarta.servlet.http.HttpServletResponse res, ObjectMapper mapper,
                                   HttpStatus status, String message) throws java.io.IOException {
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(res.getOutputStream(), new ErrorRespone(status, message));
    }

    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName(JwtService.ROLE_CLAIM);
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    private SecretKey secretKey(SecurityProperties properties) {
        return new SecretKeySpec(properties.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecurityProperties properties) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(secretKey(properties)));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecurityProperties properties) {
        return NimbusJwtDecoder.withSecretKey(secretKey(properties)).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(SecurityProperties properties) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(properties.allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
