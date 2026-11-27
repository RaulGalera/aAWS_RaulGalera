package es.florida.biblioteca.modelo;

import java.time.Instant;

/** Respuesta de GET /api/auth/yo: lo que dice el token de quien llama. */
public record YoRespuesta(String email, Rol rol, Integer socioId, String emisor, Instant expira) {
}
