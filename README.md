# AlbaLab · Backend (microservicios Spring Boot)

Backend de la app móvil [AlbaLab](https://github.com/braliaga/AlbaLab) para **CORPALIV / Alba Lab**. Son tres microservicios de negocio y un API Gateway con JWT y control de acceso por rol, todos en **Spring Boot 4.0.5 (Java 21)** con **MySQL 8.4**, más **Mailpit** (SMTP de pruebas), que se levantan juntos con **Docker Compose**.

Proyecto de la asignatura DSY1105 · Desarrollo de Aplicaciones Móviles (Duoc UC) · Evaluación Final Transversal (EFT).

## Integrantes

- Branco Aliaga
- Paulo Catalán

## Arquitectura

```
App Android ──HTTP──▶ api-gateway :9090 ──┬──▶ ms-auth         :9093 ──▶ MySQL bd_auth
                     (JWT HS256 + rol)    ├──▶ ms-vinculacion  :9092 ──▶ MySQL bd_vinculacion
                                          └──▶ ms-contenidos   :9091 ──▶ MySQL bd_contenidos
                                              ms-auth ──SMTP──▶ Mailpit :1025 (bandeja web :8025)
```

| Servicio | Puerto | Responsabilidad | Base de datos |
|---|---|---|---|
| `api-gateway` | 9090 | Punto de entrada único. Enruta por ruta, valida el JWT, aplica las reglas por rol y propaga la identidad (Spring Cloud Gateway + OAuth2 Resource Server) | — |
| `ms-auth` | 9093 | Login, registro, perfil, recuperación de contraseña y administración de usuarios y roles. Contraseñas con **BCrypt**, emite JWT (1 h) con el claim `rol` | `bd_auth` |
| `ms-vinculacion` | 9092 | Solicitudes de colaboración: CRUD, cambio de estado, historial y solicitudes propias del colaborador | `bd_vinculacion` |
| `ms-contenidos` | 9091 | Programas, casos de éxito, catálogo, indicadores y destino de aportes | `bd_contenidos` |

- Una sola instancia de MySQL con **una base por servicio**: cada microservicio solo accede a la suya (propuesta técnica, punto 4.3.3).
- Paquetes por servicio: `controller`, `service`, `repository`, `model`, `dto`, `exception`, `config`.
- Validación con Bean Validation y errores con un formato común (`ApiErrorResponse`: `status`, `message`, `campos`).

### Reglas de negocio implementadas

- Una solicitud exige nombre, al menos **un medio de contacto** (teléfono o correo), tipo de ayuda y aceptación de contacto.
- Toda solicitud nueva queda en estado **`RECIBIDA`** con fecha de creación automática.
- Estados posibles: `RECIBIDA`, `EN_REVISION`, `CONTACTADO`, `CONCRETADO`, `DESCARTADO`. `CONCRETADO` y `DESCARTADO` son finales y no admiten cambios.
- Cada cambio de estado queda en `historial_solicitud` (estado anterior, nuevo, observación y fecha).
- Los visitantes pueden **crear** solicitudes y **leer** contenido sin cuenta; el resto exige token y el **rol** que indica la tabla de la sección Roles y gateway.
- Quien se registra con `POST /auth/register` queda siempre como **COLABORADOR**; solo un ADMIN puede cambiar roles (y no el propio).

## Cómo ejecutar

Requisito: **Docker Desktop** abierto (no hace falta instalar Java, Maven ni MySQL).

```
docker compose up --build -d     # construye y levanta MySQL + los 4 servicios
docker compose ps                # estado de los contenedores
docker compose logs -f ms-vinculacion
docker compose down              # apaga (los datos quedan en el volumen mysql-data)
docker compose down -v           # apaga y borra los datos
```

- Cada `Dockerfile` es **multi-etapa**: compila el jar con Maven dentro del contenedor y lo corre sobre un JRE liviano.
- Compose espera a que MySQL esté sano (`healthcheck`) antes de arrancar los servicios.
- Al iniciar por primera vez se cargan los datos: los **usuarios de prueba** en `ms-auth` (uno por rol) y el contenido institucional en `ms-contenidos` (datos ficticios o anonimizados).
- **Mailpit** corre como servicio de Compose: recibe los correos de recuperación y los muestra en <http://localhost:8025>.

> **Puerto 9090 ocupado:** si otro programa del PC usa el puerto 9090, el gateway no arranca. Hay que liberarlo antes de ejecutar `docker compose up` (la app Android apunta a `10.0.2.2:9090`). Lo mismo aplica a 3306, 1025 y 8025.

Desarrollo sin Docker (con un MySQL local en el puerto 3306): `./mvnw spring-boot:run` dentro de cada módulo.

## Roles y usuarios de prueba

`ms-auth` crea al iniciar un usuario por rol (si no existen). Clave de todos: **`Alba2026!`**.

| Rol | Usuario de prueba |
|---|---|
| `ADMIN` | `admin@albalab.cl` |
| `GESTOR_VINCULACION` | `gestor@albalab.cl` |
| `EDITOR_CONTENIDOS` | `editor@albalab.cl` |
| `COLABORADOR` | `colaborador@albalab.cl` |

### Roles y gateway

El gateway decide por ruta y método (`api-gateway/.../config/SecurityConfig.java`; gana la primera regla que coincide). Sin el rol correcto responde 401 (sin token) o 403.

| Ruta | Quién puede |
|---|---|
| `POST /auth/login`, `/auth/register`, `/auth/recuperar`, `/auth/restablecer` | Público |
| `/auth/perfil/**` | Cualquier usuario con token |
| `/auth/usuarios/**` | `ADMIN` |
| `GET /programas`, `/casos`, `/productos`, `/indicadores`, `/destinos` | Público |
| `POST`, `PUT`, `DELETE` sobre esos mismos recursos | `EDITOR_CONTENIDOS`, `ADMIN` |
| `POST /solicitudes` | Público |
| `GET /solicitudes/mias` | `COLABORADOR`, `ADMIN` |
| Resto de `/solicitudes/**` | `GESTOR_VINCULACION`, `ADMIN` |
| Cualquier otra ruta | Cualquier usuario con token |

**Propagación de identidad:** los servicios confían en las cabeceras `X-Usuario-Email` y `X-Usuario-Rol`. El gateway (`IdentidadFilter`) **borra** las que mande el cliente y las repone solo desde el JWT ya validado; sin token válido no existen. Así `ms-auth` sabe quién edita su perfil y `ms-vinculacion` qué solicitudes devolver en `/mias`.

### Recuperación de contraseña

1. `POST /auth/recuperar {email}` responde siempre **202**, exista o no el correo (no revela cuentas).
2. Si existe, `ms-auth` genera un **código de 6 dígitos**, guarda solo su **hash BCrypt** y lo envía por correo a Mailpit (<http://localhost:8025>).
3. `POST /auth/restablecer {email, codigo, nuevaPassword}` cambia la contraseña. El código **vence a los 15 minutos**, es de **un solo uso** y se bloquea tras **5 intentos** fallidos. Todo fallo responde el mismo 400 ("El código es inválido o ya venció").
4. La contraseña nueva exige mínimo 8 caracteres, una letra y un número (misma regla en registro y cambio de contraseña).
## Endpoints

Todos se consumen a través del gateway: `http://localhost:9090` (desde el emulador Android: `http://10.0.2.2:9090`).

### ms-auth

| Método | Endpoint | Descripción | Acceso |
|---|---|---|---|
| POST | `/auth/login` | `{email, password}` → `{token, email, nombre, expiraEnSegundos}` | No |
| POST | `/auth/register` | Crea una cuenta `{email, nombre, password}` con rol `COLABORADOR` → 201 | No |
| POST | `/auth/recuperar` | `{email}` → 202 (envía el código por correo) | No |
| POST | `/auth/restablecer` | `{email, codigo, nuevaPassword}` → 204 | No |
| GET | `/auth/perfil` | Datos de la cuenta del token | Sí |
| PUT | `/auth/perfil` | Edita `{nombre, telefono}` | Sí |
| PUT | `/auth/perfil/password` | `{actual, nueva}` → 204 | Sí |
| GET | `/auth/usuarios` | Lista de usuarios | ADMIN |
| PATCH | `/auth/usuarios/{id}/rol` | Cambia el rol `{rol}`; 400 si es el propio | ADMIN |

### ms-vinculacion

| Método | Endpoint | Descripción | Acceso |
|---|---|---|---|
| POST | `/solicitudes` | Crea una solicitud (estado `RECIBIDA`); con token, queda ligada a la cuenta → 201 | No |
| GET | `/solicitudes/mias` | Solicitudes ligadas al correo del token (colaborador) | COLABORADOR, ADMIN |
| GET | `/solicitudes` | Lista todas, de la más nueva a la más antigua | GESTOR_VINCULACION, ADMIN |
| GET | `/solicitudes/{id}` | Detalle | GESTOR_VINCULACION, ADMIN |
| PUT | `/solicitudes/{id}` | Actualiza `{telefono, contactoPreferido, recibeNovedades}` | GESTOR_VINCULACION, ADMIN |
| PATCH | `/solicitudes/{id}/estado` | Cambia estado `{estado, observacion}` y registra historial | GESTOR_VINCULACION, ADMIN |
| GET | `/solicitudes/{id}/historial` | Historial de cambios de estado | GESTOR_VINCULACION, ADMIN |
| DELETE | `/solicitudes/{id}` | Elimina la solicitud y su historial → 204 | GESTOR_VINCULACION, ADMIN |
| GET | `/solicitudes/{id}/exists` | `true` / `false` | GESTOR_VINCULACION, ADMIN |

### ms-contenidos

CRUD completo para cada recurso: `/programas`, `/casos`, `/productos`, `/indicadores`, `/destinos`.

| Método | Endpoint | Rol |
|---|---|---|
| GET | `/{recurso}` y `/{recurso}/{id}` | Público |
| POST | `/{recurso}` → 201 | EDITOR_CONTENIDOS, ADMIN |
| PUT | `/{recurso}/{id}` | EDITOR_CONTENIDOS, ADMIN |
| DELETE | `/{recurso}/{id}` → 204 | EDITOR_CONTENIDOS, ADMIN |

### Ejemplos con curl

```bash
# Login
curl -X POST http://localhost:9090/auth/login -H "Content-Type: application/json" \
  -d '{"email":"gestor@albalab.cl","password":"Alba2026!"}'

# Registrar una cuenta (queda como COLABORADOR)
curl -X POST http://localhost:9090/auth/register -H "Content-Type: application/json" \
  -d '{"email":"ana@mail.cl","nombre":"Ana Perez","password":"Clave2026"}'

# Pedir el código de recuperación (míralo en http://localhost:8025) y restablecer
curl -X POST http://localhost:9090/auth/recuperar -H "Content-Type: application/json" \
  -d '{"email":"ana@mail.cl"}'
curl -X POST http://localhost:9090/auth/restablecer -H "Content-Type: application/json" \
  -d '{"email":"ana@mail.cl","codigo":"123456","nuevaPassword":"Clave2027"}'

# Crear solicitud (visitante, sin token)
curl -X POST http://localhost:9090/solicitudes -H "Content-Type: application/json" \
  -d '{"nombre":"Ana Perez","telefono":"912345678","correo":"ana@mail.cl","direccion":"Calle 123",
       "personas":3,"fechaContacto":"15/12/2026","contactoPreferido":"CORREO","tipoAyuda":"DONACION",
       "aceptaContacto":true,"recibeNovedades":false}'

# Listar (gestor)
curl http://localhost:9090/solicitudes -H "Authorization: Bearer <TOKEN>"

# Cambiar estado (gestor)
curl -X PATCH http://localhost:9090/solicitudes/1/estado -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" -d '{"estado":"CONTACTADO","observacion":"Llamada realizada"}'
```

### Swagger

Cada servicio publica su documentación OpenAPI (acceso directo a su puerto). Los puertos 9091–9093 quedan expuestos **solo para desarrollo y revisión**: al entrar directo a un servicio no pasa por el JWT del gateway. La app usa siempre el gateway (9090).

- ms-contenidos: <http://localhost:9091/doc/swagger-ui.html>
- ms-vinculacion: <http://localhost:9092/doc/swagger-ui.html>
- ms-auth: <http://localhost:9093/doc/swagger-ui.html>

## Tests

JUnit 5 + Mockito en services y controllers (MockMvc standalone, sin levantar Spring ni MySQL). **83 pruebas en total**:

```
cd ms-auth && ./mvnw test           # 43 pruebas (roles, recuperación, perfil, administración)
cd ms-vinculacion && ./mvnw test    # 25 pruebas (incluye solicitudes propias)
cd ms-contenidos && ./mvnw test     # 12 pruebas
cd api-gateway && ./mvnw test       # 3 pruebas (reglas por rol y propagación de identidad)
```

## Seguridad

- Contraseñas almacenadas solo como hash **BCrypt**.
- Autorización por rol en el gateway y propagación de identidad solo desde el JWT validado (ver Roles y gateway).
- Código de recuperación guardado solo como hash BCrypt, con vencimiento, un solo uso y límite de intentos.
- JWT firmado con **HS256** y una clave compartida entre `ms-auth` y el gateway (`JWT_SECRET` en `docker-compose.yml`).
- El login responde el mismo mensaje para correo inexistente y contraseña errónea (no revela qué cuentas existen).
- La clave JWT y la contraseña de MySQL de `docker-compose.yml` son valores de desarrollo para el proyecto académico; en producción irían en variables de entorno o un gestor de secretos.

## Trabajo colaborativo

- **Tablero Trello:** <https://trello.com/b/K9yI3OXp/albalab-app-movil>
- **Repositorio del backend:** <https://github.com/braliaga/AlbaLab-backend> · **App Android:** <https://github.com/braliaga/AlbaLab>
- **Ramas y PR:** una rama por funcionalidad (`a/microservicios`, `a/roles-y-cuentas`) integrada a `main` con Pull Request (`git log --merges --oneline`).
- **Commits por persona:** `git shortlog -sne --all`.
