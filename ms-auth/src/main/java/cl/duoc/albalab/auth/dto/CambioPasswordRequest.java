package cl.duoc.albalab.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CambioPasswordRequest(
        @NotBlank(message = "La contraseña actual es obligatoria")
        String actual,
        @NotBlank(message = "La contraseña nueva es obligatoria")
        @Pattern(regexp = Claves.REGLA, message = Claves.MENSAJE)
        String nueva
) {
}
