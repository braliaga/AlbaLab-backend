package cl.duoc.albalab.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.duoc.albalab.auth.dto.TokenResponse;
import cl.duoc.albalab.auth.exception.BadRequestException;
import cl.duoc.albalab.auth.exception.GlobalExceptionHandler;
import cl.duoc.albalab.auth.exception.ResourceNotFoundException;
import cl.duoc.albalab.auth.model.Usuario;
import cl.duoc.albalab.auth.service.AuthService;
import cl.duoc.albalab.auth.service.RecuperacionService;
import cl.duoc.albalab.auth.service.CredencialesInvalidasException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {
    @Mock
    private AuthService authService;
    @Mock
    private RecuperacionService recuperacionService;
    private MockMvc mockMvc;

    @BeforeEach
    void preparar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService, recuperacionService))
                .setControllerAdvice(new GlobalExceptionHandler(), new AuthErrorHandler())
                .build();
    }

    @Test
    void loginDevuelveToken() throws Exception {
        when(authService.login(any())).thenReturn(new TokenResponse("abc", "gestor@albalab.cl", "Gestor", "GESTOR_VINCULACION", 3600));

        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"gestor@albalab.cl\",\"password\":\"Alba2026!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("abc"));
    }

    @Test
    void loginConCredencialesMalasDevuelve401() throws Exception {
        when(authService.login(any())).thenThrow(new CredencialesInvalidasException());

        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"gestor@albalab.cl\",\"password\":\"mala\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Correo o contraseña incorrectos"));
    }

    @Test
    void loginConCorreoInvalidoDevuelve400ConElCampo() throws Exception {
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"no-es-correo\",\"password\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.email").exists());
    }

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;
    private static final Usuario USUARIO = new Usuario(1L, "ana@albalab.cl", "Ana", "hash", "COLABORADOR");

    @Test
    void registrarDevuelve201ConRolColaborador() throws Exception {
        when(authService.registrar(any())).thenReturn(USUARIO);

        mockMvc.perform(post("/auth/register").contentType(JSON)
                        .content("{\"email\":\"ana@albalab.cl\",\"nombre\":\"Ana\",\"password\":\"clave1234\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("COLABORADOR"));
    }

    @Test
    void registrarConClaveDebilDevuelve400() throws Exception {
        mockMvc.perform(post("/auth/register").contentType(JSON)
                        .content("{\"email\":\"ana@albalab.cl\",\"nombre\":\"Ana\",\"password\":\"sololetras\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.password").exists());
    }

    @Test
    void recuperarResponde202() throws Exception {
        mockMvc.perform(post("/auth/recuperar").contentType(JSON).content("{\"email\":\"ana@albalab.cl\"}"))
                .andExpect(status().isAccepted());
        verify(recuperacionService).solicitar("ana@albalab.cl");
    }

    @Test
    void recuperarConCorreoInvalidoDevuelve400() throws Exception {
        mockMvc.perform(post("/auth/recuperar").contentType(JSON).content("{\"email\":\"mal\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void restablecerDevuelve204() throws Exception {
        mockMvc.perform(post("/auth/restablecer").contentType(JSON)
                        .content("{\"email\":\"ana@albalab.cl\",\"codigo\":\"123456\",\"nuevaPassword\":\"clave1234\"}"))
                .andExpect(status().isNoContent());
    }

    @Test
    void restablecerConCodigoInvalidoDevuelve400() throws Exception {
        doThrow(new BadRequestException("El código es inválido o ya venció")).when(recuperacionService).restablecer(any());

        mockMvc.perform(post("/auth/restablecer").contentType(JSON)
                        .content("{\"email\":\"ana@albalab.cl\",\"codigo\":\"000000\",\"nuevaPassword\":\"clave1234\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void restablecerConClaveDebilDevuelve400() throws Exception {
        mockMvc.perform(post("/auth/restablecer").contentType(JSON)
                        .content("{\"email\":\"ana@albalab.cl\",\"codigo\":\"123456\",\"nuevaPassword\":\"corta\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nuevaPassword").exists());
    }

    @Test
    void perfilUsaElHeaderDelGateway() throws Exception {
        when(authService.perfil("ana@albalab.cl")).thenReturn(USUARIO);

        mockMvc.perform(get("/auth/perfil").header("X-Usuario-Email", "ana@albalab.cl"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@albalab.cl"));
    }

    @Test
    void perfilSinHeaderDevuelve400() throws Exception {
        mockMvc.perform(get("/auth/perfil")).andExpect(status().isBadRequest());
    }

    @Test
    void actualizarPerfilDevuelve200() throws Exception {
        when(authService.actualizarPerfil(eq("ana@albalab.cl"), any())).thenReturn(USUARIO);

        mockMvc.perform(put("/auth/perfil").header("X-Usuario-Email", "ana@albalab.cl").contentType(JSON)
                        .content("{\"nombre\":\"Ana\",\"telefono\":\"912345678\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void actualizarPerfilConTelefonoInvalidoDevuelve400() throws Exception {
        mockMvc.perform(put("/auth/perfil").header("X-Usuario-Email", "ana@albalab.cl").contentType(JSON)
                        .content("{\"nombre\":\"Ana\",\"telefono\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.telefono").exists());
    }

    @Test
    void cambiarPasswordDevuelve204() throws Exception {
        mockMvc.perform(put("/auth/perfil/password").header("X-Usuario-Email", "ana@albalab.cl").contentType(JSON)
                        .content("{\"actual\":\"vieja1234\",\"nueva\":\"nueva1234\"}"))
                .andExpect(status().isNoContent());
    }

    @Test
    void cambiarPasswordConActualIncorrectaDevuelve400() throws Exception {
        doThrow(new BadRequestException("La contraseña actual no coincide")).when(authService).cambiarPassword(any(), any());

        mockMvc.perform(put("/auth/perfil/password").header("X-Usuario-Email", "ana@albalab.cl").contentType(JSON)
                        .content("{\"actual\":\"mala\",\"nueva\":\"nueva1234\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void usuariosListaTodos() throws Exception {
        when(authService.listar()).thenReturn(List.of(USUARIO));

        mockMvc.perform(get("/auth/usuarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("ana@albalab.cl"));
    }

    @Test
    void cambiarRolDevuelve200() throws Exception {
        when(authService.cambiarRol(1L, "ADMIN", "admin@albalab.cl")).thenReturn(USUARIO);

        mockMvc.perform(patch("/auth/usuarios/1/rol").header("X-Usuario-Email", "admin@albalab.cl").contentType(JSON)
                        .content("{\"rol\":\"ADMIN\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void cambiarPropioRolDevuelve400() throws Exception {
        when(authService.cambiarRol(any(), any(), any())).thenThrow(new BadRequestException("No puedes cambiar tu propio rol"));

        mockMvc.perform(patch("/auth/usuarios/1/rol").header("X-Usuario-Email", "admin@albalab.cl").contentType(JSON)
                        .content("{\"rol\":\"COLABORADOR\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cambiarRolDeUsuarioInexistenteDevuelve404() throws Exception {
        when(authService.cambiarRol(any(), any(), any())).thenThrow(new ResourceNotFoundException("no existe"));

        mockMvc.perform(patch("/auth/usuarios/9/rol").header("X-Usuario-Email", "admin@albalab.cl").contentType(JSON)
                        .content("{\"rol\":\"ADMIN\"}"))
                .andExpect(status().isNotFound());
    }
}
