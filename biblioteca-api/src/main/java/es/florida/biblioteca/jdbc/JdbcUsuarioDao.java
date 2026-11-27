package es.florida.biblioteca.jdbc;

import es.florida.biblioteca.dao.UsuarioDao;
import es.florida.biblioteca.modelo.Rol;
import es.florida.biblioteca.modelo.Usuario;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.util.Locale;
import java.util.Optional;

/** Mismo estilo que JdbcAutorDao: RowMapper explícito y parámetros con nombre (nunca concatenación). */
@Repository
public class JdbcUsuarioDao implements UsuarioDao {

    private static final String SELECT_BASE =
            "SELECT id, email, password_hash, rol, socio_id FROM usuario";

    private static final RowMapper<Usuario> MAPEADOR = (rs, numFila) -> new Usuario(
            rs.getInt("id"),
            rs.getString("email"),
            rs.getString("password_hash"),
            Rol.valueOf(rs.getString("rol")),
            rs.getObject("socio_id", Integer.class)); // NULL para el bibliotecario

    private final JdbcClient jdbc;

    public JdbcUsuarioDao(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** El email se guarda y se busca SIEMPRE en minúsculas: Ana@x.com y ana@x.com son la misma cuenta. */
    static String normalizar(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    @Override
    public Optional<Usuario> buscarPorEmail(String email) {
        return jdbc.sql(SELECT_BASE + " WHERE email = :email")
                .param("email", normalizar(email))
                .query(MAPEADOR)
                .optional();
    }

    @Override
    public boolean existeEmail(String email) {
        return jdbc.sql("SELECT COUNT(*) FROM usuario WHERE email = :email")
                .param("email", normalizar(email))
                .query(Integer.class)
                .single() > 0;
    }

    @Override
    public boolean existeSocio(int socioId) {
        return jdbc.sql("SELECT COUNT(*) FROM usuario WHERE socio_id = :socioId")
                .param("socioId", socioId)
                .query(Integer.class)
                .single() > 0;
    }

    @Override
    public int insertar(String email, String passwordHash, Rol rol, Integer socioId) {
        KeyHolder clave = new GeneratedKeyHolder();
        jdbc.sql("INSERT INTO usuario (email, password_hash, rol, socio_id) "
                        + "VALUES (:email, :hash, :rol, :socioId)")
                .param("email", normalizar(email))
                .param("hash", passwordHash)
                .param("rol", rol.name())
                .param("socioId", socioId)
                .update(clave, "id");
        return clave.getKey().intValue();
    }
}
