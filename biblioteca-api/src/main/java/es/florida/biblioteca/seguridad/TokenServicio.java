package es.florida.biblioteca.seguridad;

import es.florida.biblioteca.config.BibliotecaProperties;
import es.florida.biblioteca.config.JwtProperties;
import es.florida.biblioteca.modelo.TokenRespuesta;
import es.florida.biblioteca.modelo.Usuario;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

/**
 * B2.3 · Emite el JWT (HS256) con los claims del apartado 4.3:
 * iss, sub (email), iat, exp, roles (lista) y socioId si es socio.
 */
@Service
public class TokenServicio {

    public static final String CLAIM_ROLES = "roles";
    public static final String CLAIM_SOCIO = "socioId";

    private final JwtEncoder codificador;
    private final JwtProperties jwt;
    private final String emisor;

    public TokenServicio(JwtEncoder codificador, JwtProperties jwt, BibliotecaProperties propiedades) {
        this.codificador = codificador;
        this.jwt = jwt;
        this.emisor = emisor(propiedades);
    }

    /** iss = biblioteca-<usuario de Florida>, el mismo valor que la cabecera X-Alumno. */
    public static String emisor(BibliotecaProperties propiedades) {
        return "biblioteca-" + propiedades.alumno();
    }

    public TokenRespuesta emitir(Usuario usuario) {
        Instant ahora = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(emisor)
                .subject(usuario.email())
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(jwt.segundos()))
                .claim(CLAIM_ROLES, List.of(usuario.rol().name()));
        if (usuario.socioId() != null) {
            claims.claim(CLAIM_SOCIO, usuario.socioId());
        }
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = codificador.encode(JwtEncoderParameters.from(cabecera, claims.build())).getTokenValue();
        return new TokenRespuesta(token, "Bearer", jwt.segundos(), usuario.rol());
    }
}
