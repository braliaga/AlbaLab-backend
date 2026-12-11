package cl.duoc.albalab.auth.dto;

// Regla única de contraseña nueva: mínimo 8, con al menos una letra y un número.
final class Claves {
    static final String REGLA = "^(?=.*[A-Za-z])(?=.*\\d).{8,}$";
    static final String MENSAJE = "La contraseña debe tener al menos 8 caracteres, una letra y un número";

    private Claves() {
    }
}
