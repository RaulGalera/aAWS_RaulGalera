package es.florida.biblioteca.seguridad;

import es.florida.biblioteca.excepcion.AccesoDenegadoException;
import es.florida.biblioteca.modelo.Rol;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;

/**
 * B4.1 · Quién hace la petición, construido SOLO a partir del JWT (ya validado por Spring Security).
 * Los servicios lo usan para la autorización por objeto: el socioId sale de aquí, nunca de la petición.
 */
public record UsuarioActual(String email, Rol rol, Integer socioId) {

    public static UsuarioActual de(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList(TokenServicio.CLAIM_ROLES);
        Rol rol = roles != null && roles.contains(Rol.BIBLIOTECARIO.name()) ? Rol.BIBLIOTECARIO : Rol.SOCIO;
        // El claim numérico puede llegar como Long (o Integer): se lee como Number para evitar ClassCastException
        Object socio = jwt.getClaim(TokenServicio.CLAIM_SOCIO);
        Integer socioId = socio instanceof Number n ? n.intValue() : null;
        return new UsuarioActual(jwt.getSubject(), rol, socioId);
    }

    public boolean esBibliotecario() {
        return rol == Rol.BIBLIOTECARIO;
    }

    /** El bibliotecario accede a todo; un socio, solo a lo suyo. Si no, 403. */
    public void comprobarAccesoASocio(int socioIdDelObjeto) {
        if (!esBibliotecario() && (socioId == null || socioId != socioIdDelObjeto)) {
            throw new AccesoDenegadoException("No puedes acceder a datos de otro socio");
        }
    }
}
