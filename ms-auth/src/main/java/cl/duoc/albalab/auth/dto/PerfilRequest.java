package cl.duoc.albalab.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PerfilRequest(
        @NotBlank(message = "El nombre es obligatorio")
        String nombre,
        @Pattern(regexp = "^(\\d{9})?$", message = "El teléfono debe tener 9 dígitos")
        String telefono
) {
}
