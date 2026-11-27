package es.florida.biblioteca.servicio;

import es.florida.biblioteca.dao.SocioDao;
import es.florida.biblioteca.dao.UsuarioDao;
import es.florida.biblioteca.excepcion.ConflictoException;
import es.florida.biblioteca.excepcion.CredencialesInvalidasException;
import es.florida.biblioteca.excepcion.DatosInvalidosException;
import es.florida.biblioteca.modelo.CredencialesPeticion;
import es.florida.biblioteca.modelo.Rol;
import es.florida.biblioteca.modelo.Usuario;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/** B2.4 · Registro de socios (con la política de la variante 3) y autenticación sin enumeración. */
@Service
public class UsuarioServicio {

    /** Variante 3: al menos 8 caracteres. */
    public static final int LONGITUD_MINIMA = 8;

    private final UsuarioDao usuarioDao;
    private final SocioDao socioDao;
    private final PasswordEncoder codificador;
    /**
     * Hash de una contraseña cualquiera: si el email no existe se compara igualmente contra él,
     * para que el login tarde lo mismo exista o no la cuenta (sin enumeración por tiempo).
     */
    private final String hashFicticio;

    public UsuarioServicio(UsuarioDao usuarioDao, SocioDao socioDao, PasswordEncoder codificador) {
        this.usuarioDao = usuarioDao;
        this.socioDao = socioDao;
        this.codificador = codificador;
        this.hashFicticio = codificador.encode("contrasena-que-nunca-coincide");
    }

    static String normalizar(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Crea la cuenta del socio cuyo email coincide. El rol es SIEMPRE SOCIO
     * y el socioId sale de la tabla socio, nunca del cuerpo de la petición.
     */
    @Transactional
    public Usuario registrar(CredencialesPeticion datos) {
        String email = normalizar(datos.email());
        int socioId = socioDao.buscarIdPorEmail(email)
                .orElseThrow(() -> new DatosInvalidosException("El email no corresponde a ningún socio de la biblioteca"));
        comprobarPolitica(email, datos.password());
        if (usuarioDao.existeSocio(socioId) || usuarioDao.existeEmail(email)) {
            throw new ConflictoException("Ese socio ya tiene una cuenta");
        }
        int id = usuarioDao.insertar(email, codificador.encode(datos.password()), Rol.SOCIO, socioId);
        return new Usuario(id, email, null, Rol.SOCIO, socioId);
    }

    /**
     * Política de la variante 3: al menos 8 caracteres y sin contener la parte del email
     * anterior a la @ (sin distinguir mayúsculas).
     */
    static void comprobarPolitica(String email, String password) {
        if (password.length() < LONGITUD_MINIMA) {
            throw new DatosInvalidosException("La contraseña debe tener al menos " + LONGITUD_MINIMA + " caracteres");
        }
        int arroba = email.indexOf('@');
        String local = (arroba > 0 ? email.substring(0, arroba) : email).toLowerCase(Locale.ROOT);
        if (password.toLowerCase(Locale.ROOT).contains(local)) {
            throw new DatosInvalidosException("La contraseña no puede contener la parte del email anterior a la @");
        }
    }

    /** Mismo 401 y mismo mensaje si el email no existe o si la contraseña es incorrecta. */
    public Usuario autenticar(CredencialesPeticion datos) {
        Usuario usuario = usuarioDao.buscarPorEmail(normalizar(datos.email())).orElse(null);
        String hash = usuario != null ? usuario.passwordHash() : hashFicticio;
        boolean coincide = codificador.matches(datos.password(), hash);
        if (usuario == null || !coincide) {
            throw new CredencialesInvalidasException();
        }
        return usuario;
    }
}
