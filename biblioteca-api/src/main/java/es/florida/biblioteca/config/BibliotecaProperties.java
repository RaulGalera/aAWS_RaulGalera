package es.florida.biblioteca.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Propiedades biblioteca.* de application.properties. Cada una se puede
 * sobrescribir con una variable de entorno de nombre equivalente:
 * biblioteca.prestamo.maximo  ->  BIBLIOTECA_PRESTAMO_MAXIMO.
 * (Las de biblioteca.jwt.* están en {@link JwtProperties}.)
 */
@ConfigurationProperties(prefix = "biblioteca")
public record BibliotecaProperties(
        @DefaultValue("sin-asignar") String alumno,
        @DefaultValue Prestamo prestamo,
        Bibliotecario bibliotecario) {

    public record Prestamo(
            @DefaultValue("3") int maximo,
            @DefaultValue("14") int dias) {
    }

    /** Cuenta inicial que crea {@link InicializadorBibliotecario}. La contraseña no tiene valor por defecto. */
    public record Bibliotecario(String email, String password) {
    }
}
