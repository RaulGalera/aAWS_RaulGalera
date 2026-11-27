package es.florida.biblioteca.excepcion;

/** Autorización por objeto: un socio intenta acceder a datos de otro -> 403. */
public class AccesoDenegadoException extends RuntimeException {
    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }
}
