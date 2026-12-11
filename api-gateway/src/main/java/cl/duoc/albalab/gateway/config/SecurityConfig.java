package cl.duoc.albalab.gateway.config;

import java.nio.charset.StandardCharsets;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import reactor.core.publisher.Mono;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Value("${jwt.secret}")
    private String secret;

    private static final String[] CONTENIDOS = {"/programas/**", "/casos/**", "/productos/**", "/indicadores/**", "/destinos/**"};

    // El orden importa: gana la primera regla que coincide.
    // Visitante: lee contenidos y envía solicitudes. Cada rol suma privilegios (ver README).
    @Bean
    public SecurityWebFilterChain filtroSeguridad(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(reglas -> reglas
                        .pathMatchers(HttpMethod.POST, "/auth/login", "/auth/register", "/auth/recuperar",
                                "/auth/restablecer").permitAll()
                        .pathMatchers("/auth/usuarios/**").hasRole("ADMIN")
                        .pathMatchers("/auth/perfil/**").authenticated()
                        .pathMatchers(HttpMethod.GET, CONTENIDOS).permitAll()
                        .pathMatchers(HttpMethod.POST, CONTENIDOS).hasAnyRole("EDITOR_CONTENIDOS", "ADMIN")
                        .pathMatchers(HttpMethod.PUT, CONTENIDOS).hasAnyRole("EDITOR_CONTENIDOS", "ADMIN")
                        .pathMatchers(HttpMethod.DELETE, CONTENIDOS).hasAnyRole("EDITOR_CONTENIDOS", "ADMIN")
                        .pathMatchers(HttpMethod.POST, "/solicitudes").permitAll()
                        .pathMatchers(HttpMethod.GET, "/solicitudes/mias").hasAnyRole("COLABORADOR", "ADMIN")
                        .pathMatchers("/solicitudes/**").hasAnyRole("GESTOR_VINCULACION", "ADMIN")
                        .anyExchange().authenticated())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(convertidorDeRol())))
                .build();
    }

    // Por defecto Spring lee el claim "scope"; nuestro JWT trae "rol", así que sin esto todo hasRole daría 403.
    static Converter<Jwt, Mono<AbstractAuthenticationToken>> convertidorDeRol() {
        JwtGrantedAuthoritiesConverter autoridades = new JwtGrantedAuthoritiesConverter();
        autoridades.setAuthoritiesClaimName("rol");
        autoridades.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(autoridades);
        return new ReactiveJwtAuthenticationConverterAdapter(convertidor);
    }

    // HS256 fijo: debe coincidir con el algoritmo con que ms-auth firma el token.
    @Bean
    public ReactiveJwtDecoder jwtDecoder() {
        SecretKeySpec clave = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        return NimbusReactiveJwtDecoder.withSecretKey(clave).macAlgorithm(MacAlgorithm.HS256).build();
    }
}
