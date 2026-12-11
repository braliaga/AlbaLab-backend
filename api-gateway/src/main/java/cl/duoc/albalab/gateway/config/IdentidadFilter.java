package cl.duoc.albalab.gateway.config;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

// Los servicios confían en X-Usuario-*: por eso el gateway borra lo que mande el cliente
// y solo los repone desde el JWT ya validado. Sin token válido, esos headers no existen.
@Component
public class IdentidadFilter implements GlobalFilter, Ordered {
    static final String EMAIL = "X-Usuario-Email";
    static final String ROL = "X-Usuario-Rol";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return ReactiveSecurityContextHolder.getContext()
                .flatMap(c -> Mono.justOrEmpty(c.getAuthentication()))
                .filter(JwtAuthenticationToken.class::isInstance)
                .map(a -> reescribir(exchange, (JwtAuthenticationToken) a))
                .defaultIfEmpty(reescribir(exchange, null))
                .flatMap(chain::filter);
    }

    private static ServerWebExchange reescribir(ServerWebExchange exchange, JwtAuthenticationToken token) {
        return exchange.mutate().request(r -> r.headers(h -> {
            h.remove(EMAIL);
            h.remove(ROL);
            if (token != null) {
                h.set(EMAIL, token.getName());
                token.getAuthorities().stream().map(g -> g.getAuthority())
                        .filter(a -> a.startsWith("ROLE_")).findFirst()
                        .ifPresent(a -> h.set(ROL, a.substring("ROLE_".length())));
            }
        })).build();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
