package es.florida.biblioteca.modelo;

/**
 * Fila de la tabla usuario. Lleva el hash BCrypt, así que NUNCA se devuelve tal cual
 * al cliente: los controladores responden con {@link UsuarioRespuesta}.
 * socioId es null para el bibliotecario.
 */
public record Usuario(int id, String email, String passwordHash, Rol rol, Integer socioId) {
}
