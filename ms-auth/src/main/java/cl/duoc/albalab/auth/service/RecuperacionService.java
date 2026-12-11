package cl.duoc.albalab.auth.service;

import cl.duoc.albalab.auth.dto.RestablecerRequest;
import cl.duoc.albalab.auth.exception.BadRequestException;
import cl.duoc.albalab.auth.repository.UsuarioRepository;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class RecuperacionService {
    private static final Logger log = LoggerFactory.getLogger(RecuperacionService.class);
    static final int MAX_INTENTOS = 5;
    static final int MINUTOS_VIGENCIA = 15;

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender correo;
    private final String remitente;
    private final SecureRandom azar = new SecureRandom();

    public RecuperacionService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
                               JavaMailSender correo, @Value("${recuperacion.remitente}") String remitente) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.correo = correo;
        this.remitente = remitente;
    }

    // No devuelve nada ni falla si el correo no existe o el envío falla: no se revela qué cuentas existen.
    public void solicitar(String email) {
        usuarioRepository.findByEmailIgnoreCase(email.trim()).ifPresent(u -> {
            String codigo = String.format("%06d", azar.nextInt(1_000_000));
            u.setCodigoHash(passwordEncoder.encode(codigo));
            u.setCodigoVence(LocalDateTime.now().plusMinutes(MINUTOS_VIGENCIA));
            u.setCodigoIntentos(0);
            usuarioRepository.save(u);
            try {
                SimpleMailMessage m = new SimpleMailMessage();
                m.setFrom(remitente);
                m.setTo(u.getEmail());
                m.setSubject("Código para recuperar tu contraseña · AlbaLab");
                m.setText("Tu código es " + codigo + ". Vence en " + MINUTOS_VIGENCIA + " minutos.");
                correo.send(m);
            } catch (Exception e) {
                log.error("No se pudo enviar el código de recuperación a {}", u.getEmail(), e);
            }
        });
    }

    // Sin @Transactional a propósito: el contador de intentos fallidos debe quedar guardado aunque se lance el 400.
    public void restablecer(RestablecerRequest req) {
        var u = usuarioRepository.findByEmailIgnoreCase(req.email().trim())
                .filter(x -> x.getCodigoHash() != null && x.getCodigoIntentos() < MAX_INTENTOS
                        && x.getCodigoVence().isAfter(LocalDateTime.now()))
                .orElseThrow(RecuperacionService::codigoInvalido);
        if (!passwordEncoder.matches(req.codigo().trim(), u.getCodigoHash())) {
            u.setCodigoIntentos(u.getCodigoIntentos() + 1);
            usuarioRepository.save(u);
            throw codigoInvalido();
        }
        u.setPasswordHash(passwordEncoder.encode(req.nuevaPassword()));
        u.setCodigoHash(null); // un solo uso
        u.setCodigoVence(null);
        u.setCodigoIntentos(0);
        usuarioRepository.save(u);
    }

    private static BadRequestException codigoInvalido() {
        return new BadRequestException("El código es inválido o ya venció");
    }
}
