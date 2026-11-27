package es.florida.biblioteca.modelo;

/** Respuesta de POST /api/auth/login. */
public record TokenRespuesta(String token, String tipo, long expiraEnSegundos, Rol rol) {
}
