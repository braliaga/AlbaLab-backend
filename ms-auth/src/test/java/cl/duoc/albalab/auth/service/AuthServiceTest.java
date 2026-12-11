package cl.duoc.albalab.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.duoc.albalab.auth.dto.CambioPasswordRequest;
import cl.duoc.albalab.auth.dto.LoginRequest;
import cl.duoc.albalab.auth.dto.PerfilRequest;
import cl.duoc.albalab.auth.dto.RegistroRequest;
import cl.duoc.albalab.auth.dto.TokenResponse;
import cl.duoc.albalab.auth.exception.BadRequestException;
import cl.duoc.albalab.auth.exception.ResourceNotFoundException;
import cl.duoc.albalab.auth.model.Usuario;
import cl.duoc.albalab.auth.repository.UsuarioRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock
    private UsuarioRepository repo;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final JwtService jwt = new JwtService("clave-de-pruebas-de-al-menos-32-bytes!!", 3600);
    private AuthService service;
    private Usuario gestor;

    @BeforeEach
    void preparar() {
        service = new AuthService(repo, encoder, jwt);
        gestor = new Usuario(1L, "gestor@albalab.cl", "Gestor", encoder.encode("Alba2026!"), "GESTOR_VINCULACION");
    }

    @Test
    void loginCorrectoEntregaTokenConElCorreo() {
        when(repo.findByEmailIgnoreCase("gestor@albalab.cl")).thenReturn(Optional.of(gestor));

        TokenResponse r = service.login(new LoginRequest("gestor@albalab.cl", "Alba2026!"));

        assertEquals("gestor@albalab.cl", jwt.emailDe(r.token()));
        assertEquals(3600, r.expiraEnSegundos());
    }

    @Test
    void loginConClaveErroneaLanzaCredencialesInvalidas() {
        when(repo.findByEmailIgnoreCase("gestor@albalab.cl")).thenReturn(Optional.of(gestor));

        assertThrows(CredencialesInvalidasException.class,
                () -> service.login(new LoginRequest("gestor@albalab.cl", "otra")));
    }

    @Test
    void loginConCorreoInexistenteLanzaCredencialesInvalidas() {
        when(repo.findByEmailIgnoreCase("nadie@albalab.cl")).thenReturn(Optional.empty());

        assertThrows(CredencialesInvalidasException.class,
                () -> service.login(new LoginRequest("nadie@albalab.cl", "x")));
    }

    @Test
    void registrarGuardaHashBCryptYNoLaClave() {
        when(repo.existsByEmailIgnoreCase("nuevo@albalab.cl")).thenReturn(false);
        when(repo.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        Usuario u = service.registrar(new RegistroRequest("Nuevo@AlbaLab.cl ", "Nuevo", "claveSegura1"));

        assertEquals("nuevo@albalab.cl", u.getEmail());
        assertEquals("COLABORADOR", u.getRol());
        assertNotEquals("claveSegura1", u.getPasswordHash());
        assertEquals(true, encoder.matches("claveSegura1", u.getPasswordHash()));
    }

    @Test
    void registrarCorreoRepetidoLanzaBadRequest() {
        when(repo.existsByEmailIgnoreCase("gestor@albalab.cl")).thenReturn(true);

        assertThrows(BadRequestException.class,
                () -> service.registrar(new RegistroRequest("gestor@albalab.cl", "X", "claveSegura1")));
        verify(repo, never()).save(any());
    }

    @Test
    void loginIncluyeElRolEnLaRespuestaYElToken() {
        when(repo.findByEmailIgnoreCase("gestor@albalab.cl")).thenReturn(Optional.of(gestor));

        assertEquals("GESTOR_VINCULACION", service.login(new LoginRequest("gestor@albalab.cl", "Alba2026!")).rol());
    }

    @Test
    void actualizarPerfilGuardaNombreYTelefono() {
        when(repo.findByEmailIgnoreCase("gestor@albalab.cl")).thenReturn(Optional.of(gestor));
        when(repo.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        Usuario u = service.actualizarPerfil("gestor@albalab.cl", new PerfilRequest(" Nuevo Nombre ", "912345678"));

        assertEquals("Nuevo Nombre", u.getNombre());
        assertEquals("912345678", u.getTelefono());
    }

    @Test
    void actualizarPerfilDeUsuarioInexistenteLanzaNoEncontrado() {
        when(repo.findByEmailIgnoreCase("nadie@albalab.cl")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.actualizarPerfil("nadie@albalab.cl", new PerfilRequest("X", null)));
    }

    @Test
    void cambiarPasswordConActualCorrectaGuardaElNuevoHash() {
        when(repo.findByEmailIgnoreCase("gestor@albalab.cl")).thenReturn(Optional.of(gestor));

        service.cambiarPassword("gestor@albalab.cl", new CambioPasswordRequest("Alba2026!", "nueva1234"));

        assertEquals(true, encoder.matches("nueva1234", gestor.getPasswordHash()));
    }

    @Test
    void cambiarPasswordConActualIncorrectaLanzaBadRequest() {
        when(repo.findByEmailIgnoreCase("gestor@albalab.cl")).thenReturn(Optional.of(gestor));

        assertThrows(BadRequestException.class,
                () -> service.cambiarPassword("gestor@albalab.cl", new CambioPasswordRequest("mala", "nueva1234")));
        verify(repo, never()).save(any());
    }

    @Test
    void adminCambiaElRolDeOtroUsuario() {
        when(repo.findById(1L)).thenReturn(Optional.of(gestor));
        when(repo.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        assertEquals("EDITOR_CONTENIDOS", service.cambiarRol(1L, "EDITOR_CONTENIDOS", "admin@albalab.cl").getRol());
    }

    @Test
    void adminNoPuedeCambiarSuPropioRol() {
        when(repo.findById(1L)).thenReturn(Optional.of(gestor));

        assertThrows(BadRequestException.class, () -> service.cambiarRol(1L, "ADMIN", "GESTOR@albalab.cl"));
        verify(repo, never()).save(any());
    }

    @Test
    void cambiarRolInvalidoLanzaBadRequest() {
        when(repo.findById(1L)).thenReturn(Optional.of(gestor));

        assertThrows(BadRequestException.class, () -> service.cambiarRol(1L, "SUPERMAN", "admin@albalab.cl"));
    }

    @Test
    void cambiarRolDeUsuarioInexistenteLanzaNoEncontrado() {
        when(repo.findById(9L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.cambiarRol(9L, "ADMIN", "admin@albalab.cl"));
    }
}
