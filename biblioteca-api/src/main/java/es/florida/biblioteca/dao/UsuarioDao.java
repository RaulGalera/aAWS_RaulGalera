package es.florida.biblioteca.dao;

import es.florida.biblioteca.modelo.Rol;
import es.florida.biblioteca.modelo.Usuario;

import java.util.Optional;

public interface UsuarioDao {

    /** El email se busca normalizado (minúsculas). */
    Optional<Usuario> buscarPorEmail(String email);

    boolean existeEmail(String email);

    boolean existeSocio(int socioId);

    /** Inserta la cuenta (email en minúsculas) y devuelve el id generado. */
    int insertar(String email, String passwordHash, Rol rol, Integer socioId);
}
