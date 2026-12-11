package cl.duoc.albalab.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record CambioRolRequest(
        @NotBlank(message = "El rol es obligatorio")
        String rol
) {
}
