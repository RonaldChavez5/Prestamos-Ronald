package co.edu.unal.gym.infraestructura.seguridad;

import co.edu.unal.gym.infraestructura.configuracion.PropiedadesGym;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * JWT firmados con HMAC-SHA256. La clave sale de JWT_SECRET: si falta o es corta,
 * la aplicación se niega a arrancar en vez de usar un valor por defecto inseguro.
 */
@Configuration
public class ConfiguracionJwt {
    static final int MINIMO_BYTES_SECRETO = 32;

    @Bean
    SecretKey claveFirma(PropiedadesGym propiedades) {
        var secreto = propiedades.jwt().secreto();
        if (secreto == null || secreto.getBytes(StandardCharsets.UTF_8).length < MINIMO_BYTES_SECRETO) {
            throw new IllegalStateException("Defina JWT_SECRET con al menos " + MINIMO_BYTES_SECRETO
                    + " bytes (por ejemplo: openssl rand -base64 48)");
        }
        return new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey claveFirma) {
        return new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(claveFirma));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey claveFirma, PropiedadesGym propiedades) {
        var decoder = NimbusJwtDecoder.withSecretKey(claveFirma).macAlgorithm(MacAlgorithm.HS256).build();
        // Valida firma, exp/nbf (con tolerancia de 60 s) y emisor.
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(propiedades.jwt().emisor()));
        return decoder;
    }
}

