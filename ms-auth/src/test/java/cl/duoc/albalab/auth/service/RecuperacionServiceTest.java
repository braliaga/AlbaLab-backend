package cl.duoc.albalab.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.duoc.albalab.auth.dto.RestablecerRequest;
import cl.duoc.albalab.auth.exception.BadRequestException;
import cl.duoc.albalab.auth.model.Usuario;
import cl.duoc.albalab.auth.repository.UsuarioRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class RecuperacionServiceTest {
    @Mock
    private UsuarioRepository repo;
    @Mock
    private JavaMailSender correo;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private RecuperacionService service;
    private Usuario usuario;

    @BeforeEach
    void preparar() {
        service = new RecuperacionService(repo, encoder, correo, "no-responder@albalab.cl");
        usuario = new Usuario(1L, "ana@albalab.cl", "Ana", encoder.encode("vieja1234"), "COLABORADOR");
    }

    private void conCodigo(String codigo, LocalDateTime vence, int intentos) {
        usuario.setCodigoHash(encoder.encode(codigo));
        usuario.setCodigoVence(vence);
        usuario.setCodigoIntentos(intentos);
        when(repo.findByEmailIgnoreCase("ana@albalab.cl")).thenReturn(Optional.of(usuario));
    }

    private RestablecerRequest req(String codigo) {
        return new RestablecerRequest("ana@albalab.cl", codigo, "nueva1234");
    }

    @Test
    void solicitarGuardaHashYEnviaCodigoDe6Digitos() {
        when(repo.findByEmailIgnoreCase("ana@albalab.cl")).thenReturn(Optional.of(usuario));

        service.solicitar("ana@albalab.cl");

        ArgumentCaptor<SimpleMailMessage> m = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(correo).send(m.capture());
        String codigo = m.getValue().getText().replaceAll("\\D", "").substring(0, 6);
        assertEquals(6, codigo.length());
        assertTrue(encoder.matches(codigo, usuario.getCodigoHash()));
        assertTrue(usuario.getCodigoVence().isAfter(LocalDateTime.now().plusMinutes(14)));
    }

    @Test
    void solicitarConCorreoInexistenteNoFallaNiEnvia() {
        when(repo.findByEmailIgnoreCase("nadie@albalab.cl")).thenReturn(Optional.empty());

        service.solicitar("nadie@albalab.cl");

        verify(correo, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void solicitarNoFallaSiElCorreoNoSePuedeEnviar() {
        when(repo.findByEmailIgnoreCase("ana@albalab.cl")).thenReturn(Optional.of(usuario));
        doThrow(new MailSendException("sin servidor")).when(correo).send(any(SimpleMailMessage.class));

        service.solicitar("ana@albalab.cl");

        assertNotNull(usuario.getCodigoHash());
    }

    @Test
    void restablecerConCodigoCorrectoCambiaLaClaveYLoConsume() {
        conCodigo("123456", LocalDateTime.now().plusMinutes(5), 0);

        service.restablecer(req("123456"));

        assertTrue(encoder.matches("nueva1234", usuario.getPasswordHash()));
        assertNull(usuario.getCodigoHash());
    }

    @Test
    void restablecerConCodigoVencidoLanzaBadRequest() {
        conCodigo("123456", LocalDateTime.now().minusMinutes(1), 0);

        assertThrows(BadRequestException.class, () -> service.restablecer(req("123456")));
        verify(repo, never()).save(any());
    }

    @Test
    void restablecerConCodigoYaUsadoLanzaBadRequest() {
        conCodigo("123456", LocalDateTime.now().plusMinutes(5), 0);
        usuario.setCodigoHash(null);

        assertThrows(BadRequestException.class, () -> service.restablecer(req("123456")));
    }

    @Test
    void restablecerConCodigoIncorrectoSumaUnIntento() {
        conCodigo("123456", LocalDateTime.now().plusMinutes(5), 0);

        assertThrows(BadRequestException.class, () -> service.restablecer(req("000000")));

        assertEquals(1, usuario.getCodigoIntentos());
        verify(repo).save(usuario);
    }

    @Test
    void tras5IntentosFallidosElCodigoCorrectoYaNoSirve() {
        conCodigo("123456", LocalDateTime.now().plusMinutes(5), 5);

        assertThrows(BadRequestException.class, () -> service.restablecer(req("123456")));
        assertTrue(encoder.matches("vieja1234", usuario.getPasswordHash()));
    }

    @Test
    void restablecerConCorreoInexistenteLanzaBadRequest() {
        when(repo.findByEmailIgnoreCase("ana@albalab.cl")).thenReturn(Optional.empty());

        assertThrows(BadRequestException.class, () -> service.restablecer(req("123456")));
    }
}
