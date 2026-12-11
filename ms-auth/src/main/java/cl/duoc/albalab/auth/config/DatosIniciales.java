package cl.duoc.albalab.auth.config;

import cl.duoc.albalab.auth.model.Rol;
import cl.duoc.albalab.auth.repository.UsuarioRepository;
import cl.duoc.albalab.auth.service.AuthService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Migra el rol heredado "GESTOR" y crea (si faltan) un usuario de prueba por rol.
@Configuration
public class DatosIniciales {
    @Bean
    public CommandLineRunner crearUsuariosDePrueba(UsuarioRepository repo, AuthService authService,
                                                   @Value("${usuarios-prueba.password}") String password) {
        return args -> {
            repo.findAll().stream().filter(u -> "GESTOR".equals(u.getRol())).forEach(u -> {
                u.setRol(Rol.GESTOR_VINCULACION.name());
                repo.save(u);
            });
            crear(repo, authService, "admin@albalab.cl", "Administrador", password, Rol.ADMIN);
            crear(repo, authService, "gestor@albalab.cl", "Equipo de Vinculación", password, Rol.GESTOR_VINCULACION);
            crear(repo, authService, "editor@albalab.cl", "Editor de Contenidos", password, Rol.EDITOR_CONTENIDOS);
            crear(repo, authService, "colaborador@albalab.cl", "Colaborador de Prueba", password, Rol.COLABORADOR);
        };
    }

    private static void crear(UsuarioRepository repo, AuthService auth, String email, String nombre, String password, Rol rol) {
        if (!repo.existsByEmailIgnoreCase(email)) {
            auth.crearUsuario(email, nombre, password, rol);
        }
    }
}
