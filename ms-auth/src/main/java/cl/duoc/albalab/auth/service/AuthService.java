package cl.duoc.albalab.auth.service;

import cl.duoc.albalab.auth.dto.CambioPasswordRequest;
import cl.duoc.albalab.auth.dto.LoginRequest;
import cl.duoc.albalab.auth.dto.PerfilRequest;
import cl.duoc.albalab.auth.dto.RegistroRequest;
import cl.duoc.albalab.auth.dto.TokenResponse;
import cl.duoc.albalab.auth.exception.BadRequestException;
import cl.duoc.albalab.auth.exception.ResourceNotFoundException;
import cl.duoc.albalab.auth.model.Rol;
import cl.duoc.albalab.auth.model.Usuario;
import cl.duoc.albalab.auth.repository.UsuarioRepository;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public TokenResponse login(LoginRequest req) {
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(req.email().trim())
                .orElseThrow(CredencialesInvalidasException::new);
        if (!passwordEncoder.matches(req.password(), usuario.getPasswordHash())) {
            throw new CredencialesInvalidasException();
        }
        String token = jwtService.generar(usuario.getEmail(), usuario.getRol());
        return new TokenResponse(token, usuario.getEmail(), usuario.getNombre(), usuario.getRol(),
                jwtService.getDuracionSegundos());
    }

    // El registro público SIEMPRE crea colaboradores: otro rol solo lo asigna un admin.
    public Usuario registrar(RegistroRequest req) {
        return crearUsuario(req.email(), req.nombre(), req.password(), Rol.COLABORADOR);
    }

    public Usuario crearUsuario(String email, String nombre, String password, Rol rol) {
        String correo = email.trim().toLowerCase();
        if (usuarioRepository.existsByEmailIgnoreCase(correo)) {
            throw new BadRequestException("Ya existe un usuario con ese correo");
        }
        return usuarioRepository.save(new Usuario(null, correo, nombre.trim(), passwordEncoder.encode(password), rol.name()));
    }

    public Usuario perfil(String email) {
        return usuarioRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("El usuario no existe"));
    }

    public Usuario actualizarPerfil(String email, PerfilRequest req) {
        Usuario u = perfil(email);
        u.setNombre(req.nombre().trim());
        u.setTelefono(req.telefono() == null || req.telefono().isBlank() ? null : req.telefono());
        return usuarioRepository.save(u);
    }

    public void cambiarPassword(String email, CambioPasswordRequest req) {
        Usuario u = perfil(email);
        if (!passwordEncoder.matches(req.actual(), u.getPasswordHash())) {
            throw new BadRequestException("La contraseña actual no coincide");
        }
        u.setPasswordHash(passwordEncoder.encode(req.nueva()));
        usuarioRepository.save(u);
    }

    public List<Usuario> listar() {
        return usuarioRepository.findAll();
    }

    public Usuario cambiarRol(Long id, String rol, String emailAdmin) {
        Usuario u = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("El usuario " + id + " no existe"));
        if (u.getEmail().equalsIgnoreCase(emailAdmin)) {
            throw new BadRequestException("No puedes cambiar tu propio rol");
        }
        try {
            u.setRol(Rol.valueOf(rol.trim()).name());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Rol inválido: " + rol);
        }
        return usuarioRepository.save(u);
    }
}
