package cl.duoc.albalab.gateway.config;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class SecurityConfigTest {
    @Test
    void elClaimRolSeConvierteEnAutoridadRoleAdmin() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS256").subject("admin@albalab.cl").claim("rol", "ADMIN").build();

        var token = SecurityConfig.convertidorDeRol().convert(jwt).block();

        List<String> autoridades = token.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        assertTrue(autoridades.contains("ROLE_ADMIN"));
    }
}
