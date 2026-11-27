package es.florida.biblioteca.modelo;

/** DTO de salida del registro: los datos de la cuenta SIN el hash de la contraseña. */
public record UsuarioRespuesta(int id, String email, Rol rol, Integer socioId) {

    public static UsuarioRespuesta de(Usuario u) {
        return new UsuarioRespuesta(u.id(), u.email(), u.rol(), u.socioId());
    }
}
