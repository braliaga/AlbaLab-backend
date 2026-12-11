package cl.duoc.albalab.gateway.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import java.util.List;

class IdentidadFilterTest {
    private final IdentidadFilter filtro = new IdentidadFilter();

    private ServerWebExchange pedir(JwtAuthenticationToken auth) {
        AtomicReference<ServerWebExchange> recibido = new AtomicReference<>();
        MockServerWebExchange entrada = MockServerWebExchange.from(MockServerHttpRequest.get("/solicitudes/mias")
                .header("X-Usuario-Email", "gestor@albalab.cl").header("X-Usuario-Rol", "ADMIN").build());
        Mono<Void> flujo = filtro.filter(entrada, e -> {
            recibido.set(e);
            return Mono.empty();
        });
        if (auth != null) {
            flujo = flujo.contextWrite(ReactiveSecurityContextHolder.withAuthentication(auth));
        }
        flujo.block();
        return recibido.get();
    }

    @Test
    void sinTokenBorraLosHeadersQueMandoElCliente() {
        var headers = pedir(null).getRequest().getHeaders();

        assertNull(headers.getFirst("X-Usuario-Email"));
        assertNull(headers.getFirst("X-Usuario-Rol"));
    }

    @Test
    void conTokenReponeLosHeadersDesdeElPrincipal() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS256").subject("ana@albalab.cl").claim("rol", "COLABORADOR").build();
        var auth = new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_COLABORADOR")));

        var headers = pedir(auth).getRequest().getHeaders();

        assertEquals("ana@albalab.cl", headers.getFirst("X-Usuario-Email"));
        assertEquals("COLABORADOR", headers.getFirst("X-Usuario-Rol"));
    }
}
