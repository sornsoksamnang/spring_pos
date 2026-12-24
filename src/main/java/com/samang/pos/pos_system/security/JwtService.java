package com.samang.pos.pos_system.security;

import com.samang.pos.pos_system.entity.Role;
import com.samang.pos.pos_system.entity.AppUser;
import com.samang.pos.pos_system.entity.ShopAccount;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class JwtService {
    public static final String ROLE_CLAIM = "role";
    public static final String USER_ID_CLAIM = "uid";
    /** The role claim on shopper tokens. Not a staff {@link Role}, on purpose. */
    public static final String SHOPPER_ROLE = "SHOPPER";

    /** Shoppers stay signed in on their own phone for a month. */
    static final Duration SHOPPER_TOKEN_LIFETIME = Duration.ofDays(30);

    private final JwtEncoder jwtEncoder;
    private final SecurityProperties properties;

    public record IssuedToken(String value, Instant expiresAt) {
    }

    public IssuedToken issue(AppUser user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(properties.tokenLifetime());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("pos-system")
                .subject(user.getUsername())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim(ROLE_CLAIM, user.getRole().name())
                .claim(USER_ID_CLAIM, user.getId())
                .build();
        return sign(claims, expiresAt);
    }

    /**
     * A shop account's token. Its subject is "shopper:{id}" so it can never be mistaken for a staff username,
     * and its role only opens /shop/account/** (see SecurityConfig).
     */
    public IssuedToken issueForShopper(ShopAccount account) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(SHOPPER_TOKEN_LIFETIME);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("pos-system")
                .subject("shopper:" + account.getId())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim(ROLE_CLAIM, SHOPPER_ROLE)
                .claim(USER_ID_CLAIM, account.getId())
                .build();
        return sign(claims, expiresAt);
    }

    private IssuedToken sign(JwtClaimsSet claims, Instant expiresAt) {
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, expiresAt);
    }
}
