package cl.duoc.albalab.auth.controller;

import cl.duoc.albalab.auth.dto.CambioPasswordRequest;
import cl.duoc.albalab.auth.dto.CambioRolRequest;
import cl.duoc.albalab.auth.dto.LoginRequest;
import cl.duoc.albalab.auth.dto.PerfilRequest;
import cl.duoc.albalab.auth.dto.RecuperarRequest;
import cl.duoc.albalab.auth.dto.RegistroRequest;
import cl.duoc.albalab.auth.dto.RestablecerRequest;
import cl.duoc.albalab.auth.dto.TokenResponse;
import cl.duoc.albalab.auth.dto.UsuarioResponse;
import cl.duoc.albalab.auth.service.AuthService;
import cl.duoc.albalab.auth.service.RecuperacionService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// X-Usuario-Email lo repone el gateway desde el JWT validado (borra el que mande el cliente).
@RestController
@RequestMapping("/auth")
public class AuthController {
    private static final String EMAIL = "X-Usuario-Email";

    private final AuthService authService;
    private final RecuperacionService recuperacionService;

    public AuthController(AuthService authService, RecuperacionService recuperacionService) {
        this.authService = authService;
        this.recuperacionService = recuperacionService;
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest req) {
        return ResponseEntity.ok(authService.login(req));
    }

    @PostMapping("/register")
    public ResponseEntity<UsuarioResponse> registrar(@Valid @RequestBody RegistroRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(UsuarioResponse.fromModel(authService.registrar(req)));
    }

    @PostMapping("/recuperar")
    public ResponseEntity<Void> recuperar(@Valid @RequestBody RecuperarRequest req) {
        recuperacionService.solicitar(req.email());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/restablecer")
    public ResponseEntity<Void> restablecer(@Valid @RequestBody RestablecerRequest req) {
        recuperacionService.restablecer(req);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/perfil")
    public ResponseEntity<UsuarioResponse> perfil(@RequestHeader(EMAIL) String email) {
        return ResponseEntity.ok(UsuarioResponse.fromModel(authService.perfil(email)));
    }

    @PutMapping("/perfil")
    public ResponseEntity<UsuarioResponse> actualizarPerfil(@RequestHeader(EMAIL) String email,
                                                            @Valid @RequestBody PerfilRequest req) {
        return ResponseEntity.ok(UsuarioResponse.fromModel(authService.actualizarPerfil(email, req)));
    }

    @PutMapping("/perfil/password")
    public ResponseEntity<Void> cambiarPassword(@RequestHeader(EMAIL) String email,
                                                @Valid @RequestBody CambioPasswordRequest req) {
        authService.cambiarPassword(email, req);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/usuarios")
    public ResponseEntity<List<UsuarioResponse>> usuarios() {
        return ResponseEntity.ok(authService.listar().stream().map(UsuarioResponse::fromModel).toList());
    }

    @PatchMapping("/usuarios/{id}/rol")
    public ResponseEntity<UsuarioResponse> cambiarRol(@PathVariable Long id, @RequestHeader(EMAIL) String emailAdmin,
                                                      @Valid @RequestBody CambioRolRequest req) {
        return ResponseEntity.ok(UsuarioResponse.fromModel(authService.cambiarRol(id, req.rol(), emailAdmin)));
    }
}
