package es.florida.biblioteca.excepcion;

/** Login fallido -> 401. El mismo mensaje tanto si el email no existe como si la contraseña falla. */
public class CredencialesInvalidasException extends RuntimeException {
    public CredencialesInvalidasException() {
        super("Email o contraseña incorrectos");
    }
}
