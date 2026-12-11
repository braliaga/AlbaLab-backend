package cl.duoc.albalab.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record RegistroRequest(
        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato válido")
        String email,
        @NotBlank(message = "El nombre es obligatorio")
        String nombre,
        @NotBlank(message = "La contraseña es obligatoria")
        @Pattern(regexp = Claves.REGLA, message = Claves.MENSAJE)
        String password
) {
}
