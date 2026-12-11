package cl.duoc.albalab.auth.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "usuarios")
@Data
@NoArgsConstructor
public class Usuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String nombre;

    private String telefono;

    // Nunca la contraseña en texto plano: solo el hash BCrypt.
    @Column(nullable = false)
    private String passwordHash;

    // String y no enum: así filas heredadas ("GESTOR") se cargan igual y se migran al iniciar.
    @Column(nullable = false)
    private String rol;

    // Código de recuperación: solo su hash, con vencimiento y contador de intentos fallidos.
    private String codigoHash;
    private LocalDateTime codigoVence;
    private int codigoIntentos;

    public Usuario(Long id, String email, String nombre, String passwordHash, String rol) {
        this.id = id;
        this.email = email;
        this.nombre = nombre;
        this.passwordHash = passwordHash;
        this.rol = rol;
    }
}
