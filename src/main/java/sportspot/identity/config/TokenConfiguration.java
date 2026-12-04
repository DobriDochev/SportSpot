package sportspot.identity.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.util.Base64;

@Configuration
class TokenConfiguration {
    static final String ISSUER = "sportspot";

    @Bean
    SecretKey authSigningKey(@Value("${sportspot.auth.signing-key:}") String configuredKey) {
        byte[] key;
        if (configuredKey.isBlank()) {
            key = new byte[32];
            new SecureRandom().nextBytes(key);
        } else {
            key = Base64.getDecoder().decode(configuredKey);
            if (key.length < 32) {
                throw new IllegalArgumentException("SportSpot auth signing key must contain at least 32 bytes");
            }
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey authSigningKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(authSigningKey));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey authSigningKey) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(authSigningKey).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        return decoder;
    }
}
