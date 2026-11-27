package es.florida.biblioteca.modelo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de POST /api/auth/registro y /api/auth/login: {"email","password"}.
 * Cualquier otro campo (por ejemplo "rol") se ignora: el record no lo tiene.
 */
public record CredencialesPeticion(
        @NotBlank(message = "el email es obligatorio")
        @Size(max = 160, message = "el email no puede superar 160 caracteres")
        String email,

        @NotBlank(message = "la contraseña es obligatoria")
        @Size(max = 72, message = "la contraseña no puede superar 72 caracteres") // límite de BCrypt
        String password) {

    /** Que la contraseña nunca acabe en un log por accidente. */
    @Override
    public String toString() {
        return "CredencialesPeticion[email=" + email + ", password=****]";
    }
}
