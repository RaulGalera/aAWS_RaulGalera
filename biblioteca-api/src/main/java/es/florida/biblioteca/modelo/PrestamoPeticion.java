package es.florida.biblioteca.modelo;

import jakarta.validation.constraints.NotNull;

/**
 * Cuerpo de POST /api/prestamos: {"libroId":3,"socioId":1}.
 * aJWT: socioId es obligatorio para el bibliotecario; un socio puede omitirlo (se toma de su token).
 */
public record PrestamoPeticion(
        @NotNull(message = "el libro es obligatorio") Integer libroId,
        Integer socioId) {
}
