package co.edu.unal.gym.infraestructura.seguridad;

import co.edu.unal.gym.aplicacion.ServicioAutenticacion;
import co.edu.unal.gym.dominio.Usuario;
import co.edu.unal.gym.infraestructura.configuracion.PropiedadesGym;
import java.time.Clock;
import java.time.Duration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/** Adaptador del puerto Tokens: emite el access token de vida corta. */
@Component
public class EmisorTokensJwt implements ServicioAutenticacion.Tokens {
    public static final String CLAIM_ROL = "rol";

    private final JwtEncoder encoder;
    private final Clock reloj;
    private final Duration duracion;
    private final String emisor;

    public EmisorTokensJwt(JwtEncoder encoder, Clock reloj, PropiedadesGym propiedades) {
        this.encoder = encoder;
        this.reloj = reloj;
        this.duracion = propiedades.jwt().duracion();
        this.emisor = propiedades.jwt().emisor();
        if (duracion.isNegative() || duracion.isZero() || duracion.compareTo(Duration.ofHours(1)) > 0) {
            throw new IllegalStateException("JWT_DURACION debe estar entre 1 segundo y 1 hora");
        }
    }

    @Override
    public ServicioAutenticacion.Token emitir(Usuario usuario) {
        var ahora = reloj.instant();
        var expira = ahora.plus(duracion);
        var claims = JwtClaimsSet.builder()
                .issuer(emisor)
                .subject(usuario.id().toString())
                .issuedAt(ahora)
                .expiresAt(expira)
                .claim(CLAIM_ROL, usuario.rol().name())
                .build();
        var cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        var valor = encoder.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
        return new ServicioAutenticacion.Token(valor, expira);
    }
}

