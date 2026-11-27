package es.florida.biblioteca.seguridad;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import es.florida.biblioteca.config.BibliotecaProperties;
import es.florida.biblioteca.config.JwtProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

/**
 * Configuración de seguridad: BCrypt (B1), JWT HS256 (B2) y reglas por ruta (B3).
 * API sin estado: ni sesiones ni CSRF (no hay cookies que un tercero pueda aprovechar).
 */
@Configuration
public class ConfiguracionSeguridad {

    private static final String BIBLIOTECARIO = "BIBLIOTECARIO";

    /** BCrypt (coste 10 por defecto): hash de 60 caracteres que empieza por $2a$10$, con sal aleatoria. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // ---------------------------------------------------------------- B2.2 · JWT

    private static SecretKey clave(JwtProperties jwt) {
        return new SecretKeySpec(jwt.secretoEnBytes(), "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(JwtProperties jwt) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(clave(jwt)));
    }

    /** Solo acepta HS256 (un token con otro "alg" se rechaza), comprueba exp/nbf y que iss sea el nuestro. */
    @Bean
    public JwtDecoder jwtDecoder(JwtProperties jwt, BibliotecaProperties propiedades) {
        NimbusJwtDecoder decodificador = NimbusJwtDecoder.withSecretKey(clave(jwt))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decodificador.setJwtValidator(JwtValidators.createDefaultWithIssuer(TokenServicio.emisor(propiedades)));
        return decodificador;
    }

    /** B3.2 · claim "roles": ["BIBLIOTECARIO"]  ->  autoridad ROLE_BIBLIOTECARIO (la que usa hasRole). */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter autoridades = new JwtGrantedAuthoritiesConverter();
        autoridades.setAuthoritiesClaimName(TokenServicio.CLAIM_ROLES);
        autoridades.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(autoridades);
        return convertidor;
    }

    // ---------------------------------------------------------------- B5.1 · 401 / 403

    /**
     * 401 y 403 se delegan en el HandlerExceptionResolver de Spring MVC: así llegan a
     * ManejadorErrores y salen con el formato común (y la cabecera X-Alumno del filtro).
     */
    @Bean
    public AuthenticationEntryPoint puntoEntrada(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolutor) {
        return (HttpServletRequest pet, HttpServletResponse resp, AuthenticationException e) -> {
            resp.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            resolutor.resolveException(pet, resp, null, e);
        };
    }

    @Bean
    public AccessDeniedHandler manejadorAccesoDenegado(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolutor) {
        return (pet, resp, e) -> resolutor.resolveException(pet, resp, null, e);
    }

    // ---------------------------------------------------------------- B3.1 · reglas

    @Bean
    public SecurityFilterChain cadenaSeguridad(HttpSecurity http,
                                               JwtAuthenticationConverter convertidor,
                                               AuthenticationEntryPoint puntoEntrada,
                                               AccessDeniedHandler manejadorAccesoDenegado) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .requestCache(AbstractHttpConfigurer::disable)
            // La PRIMERA regla que encaja es la que se aplica: de lo más concreto a lo más general
            .authorizeHttpRequests(a -> a
                // Público
                .requestMatchers("/error").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/estado").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/registro", "/api/auth/login").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/yo").authenticated()
                // Variante 3: el historial va ANTES que GET /api/libros/** (si no, quedaría público)
                .requestMatchers(HttpMethod.GET, "/api/libros/*/historial").hasRole(BIBLIOTECARIO)
                // Catálogo: lectura pública, escritura solo bibliotecario
                .requestMatchers(HttpMethod.GET, "/api/autores/**", "/api/libros/**").permitAll()
                .requestMatchers("/api/autores/**", "/api/libros/**").hasRole(BIBLIOTECARIO)
                // Socios: ficha y préstamos propios -> autenticado + comprobación por objeto en el servicio
                .requestMatchers(HttpMethod.GET, "/api/socios/*", "/api/socios/*/prestamos").authenticated()
                .requestMatchers("/api/socios/**").hasRole(BIBLIOTECARIO)
                // Préstamos: uno concreto y el alta -> autenticado + comprobación por objeto en el servicio
                .requestMatchers(HttpMethod.GET, "/api/prestamos/*").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/prestamos").authenticated()
                .requestMatchers("/api/prestamos/**").hasRole(BIBLIOTECARIO) // lista y devoluciones
                // Cualquier otra ruta: hace falta token
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o
                .jwt(j -> j.jwtAuthenticationConverter(convertidor))
                .authenticationEntryPoint(puntoEntrada)          // token ausente, mal formado o caducado
                .accessDeniedHandler(manejadorAccesoDenegado))
            .exceptionHandling(e -> e
                .authenticationEntryPoint(puntoEntrada)
                .accessDeniedHandler(manejadorAccesoDenegado));
        return http.build();
    }
}
