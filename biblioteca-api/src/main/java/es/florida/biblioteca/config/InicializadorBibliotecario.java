package es.florida.biblioteca.config;

import es.florida.biblioteca.dao.UsuarioDao;
import es.florida.biblioteca.modelo.Rol;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * B1.4 · Al arrancar, crea la cuenta del bibliotecario si todavía no existe (idempotente:
 * al reiniciar no se duplica). Los datos llegan de configuración / variables de entorno.
 */
@Component
public class InicializadorBibliotecario implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(InicializadorBibliotecario.class);

    private final UsuarioDao usuarioDao;
    private final PasswordEncoder codificador;
    private final BibliotecaProperties propiedades;

    public InicializadorBibliotecario(UsuarioDao usuarioDao, PasswordEncoder codificador,
                                      BibliotecaProperties propiedades) {
        this.usuarioDao = usuarioDao;
        this.codificador = codificador;
        this.propiedades = propiedades;
    }

    @Override
    public void run(ApplicationArguments args) {
        BibliotecaProperties.Bibliotecario datos = propiedades.bibliotecario();
        if (datos == null || datos.email() == null || datos.email().isBlank()
                || datos.password() == null || datos.password().isBlank()) {
            throw new IllegalStateException("Faltan biblioteca.bibliotecario.email / "
                    + "BIBLIOTECA_BIBLIOTECARIO_PASSWORD: no se puede crear la cuenta del bibliotecario");
        }
        if (usuarioDao.existeEmail(datos.email())) {
            LOG.info("La cuenta del bibliotecario ya existe: no se crea de nuevo");
            return;
        }
        usuarioDao.insertar(datos.email(), codificador.encode(datos.password()), Rol.BIBLIOTECARIO, null);
        LOG.info("Cuenta del bibliotecario creada");
    }
}
