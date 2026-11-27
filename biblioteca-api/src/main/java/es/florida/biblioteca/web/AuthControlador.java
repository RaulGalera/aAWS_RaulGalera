package es.florida.biblioteca.web;

import es.florida.biblioteca.modelo.CredencialesPeticion;
import es.florida.biblioteca.modelo.TokenRespuesta;
import es.florida.biblioteca.modelo.UsuarioRespuesta;
import es.florida.biblioteca.modelo.YoRespuesta;
import es.florida.biblioteca.seguridad.TokenServicio;
import es.florida.biblioteca.seguridad.UsuarioActual;
import es.florida.biblioteca.servicio.UsuarioServicio;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** B2.5 · /api/auth: registro, login y datos del token. */
@RestController
@RequestMapping("/api/auth")
public class AuthControlador {

    private final UsuarioServicio usuarios;
    private final TokenServicio tokens;

    public AuthControlador(UsuarioServicio usuarios, TokenServicio tokens) {
        this.usuarios = usuarios;
        this.tokens = tokens;
    }

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioRespuesta registro(@Valid @RequestBody CredencialesPeticion datos) {
        return UsuarioRespuesta.de(usuarios.registrar(datos)); // DTO sin hash
    }

    @PostMapping("/login")
    public TokenRespuesta login(@Valid @RequestBody CredencialesPeticion datos) {
        return tokens.emitir(usuarios.autenticar(datos));
    }

    @GetMapping("/yo")
    public YoRespuesta yo(@AuthenticationPrincipal Jwt jwt) {
        UsuarioActual actual = UsuarioActual.de(jwt);
        return new YoRespuesta(actual.email(), actual.rol(), actual.socioId(),
                jwt.getClaimAsString("iss"), jwt.getExpiresAt());
    }
}
