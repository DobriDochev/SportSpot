package sportspot.identity.config;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;
import sportspot.identity.model.AppUser;

import java.time.Duration;
import java.time.Instant;

@Component
public class AccessTokens {
    public static final Duration LIFETIME = Duration.ofMinutes(15);

    private final JwtEncoder encoder;

    public AccessTokens(JwtEncoder encoder) {
        this.encoder = encoder;
    }

    public String issue(AppUser account) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(TokenConfiguration.ISSUER)
                .subject(account.getEmail())
                .issuedAt(now)
                .expiresAt(now.plus(LIFETIME))
                .claim("scope", "ROLE_" + account.getRole().name())
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
