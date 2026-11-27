package es.florida.biblioteca.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;

/**
 * B2.1 · Propiedades biblioteca.jwt.*. Se validan al arrancar: si el secreto falta o es corto,
 * o la duración no es positiva, el contexto NO se crea y la API no arranca.
 *
 * @param secreto clave HMAC (BIBLIOTECA_JWT_SECRETO): al menos 32 bytes para HS256
 * @param minutos duración del token (variante 3: 60; BIBLIOTECA_JWT_MINUTOS)
 */
@ConfigurationProperties(prefix = "biblioteca.jwt")
public record JwtProperties(String secreto, int minutos) {

    public static final int BYTES_MINIMOS = 32; // 256 bits: lo que exige HS256

    public JwtProperties {
        // Si la variable no existe, Spring puede dejar el placeholder sin resolver tal cual: también es "falta"
        if (secreto == null || secreto.isBlank() || secreto.startsWith("${")) {
            throw new IllegalArgumentException("Falta biblioteca.jwt.secreto (variable BIBLIOTECA_JWT_SECRETO)");
        }
        if (secreto.getBytes(StandardCharsets.UTF_8).length < BYTES_MINIMOS) {
            throw new IllegalArgumentException("biblioteca.jwt.secreto debe tener al menos "
                    + BYTES_MINIMOS + " bytes (genera uno con: openssl rand -base64 48)");
        }
        if (minutos <= 0) {
            throw new IllegalArgumentException("biblioteca.jwt.minutos debe ser mayor que 0");
        }
    }

    public byte[] secretoEnBytes() {
        return secreto.getBytes(StandardCharsets.UTF_8);
    }

    public long segundos() {
        return minutos * 60L;
    }

    /** Que el secreto no aparezca si alguien registra estas propiedades en el log. */
    @Override
    public String toString() {
        return "JwtProperties[secreto=****, minutos=" + minutos + "]";
    }
}
