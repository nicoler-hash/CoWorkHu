# CoWorkHub

Aplicación web para gestionar una red de coworking: miembros, sedes, salas, equipamiento, servicios adicionales,
planes de membresía, disponibilidad y reservas. Evita reservas duplicadas (incluso con solicitudes simultáneas),
controla las horas mensuales que consume cada miembro, aplica una regla uniforme para el cobro de cancelaciones y
limita a cada usuario a lo que le corresponde según su rol.

Proyecto final individual — Spring Boot R2 (módulos 01 a 08).

**Integrante:** Nicole Rodríguez

## Tecnologías utilizadas

| Capa | Tecnología |
|---|---|
| Backend | Java 21, Spring Boot 4.1.x, Maven, Spring Data JPA (Hibernate), Spring Security (JWT con Nimbus), Bean Validation, Actuator |
| Base de datos | MySQL 8 (`mysql-connector-j`) |
| Documentación | springdoc-openapi 3.1.0 (Swagger UI) |
| Frontend | HTML, CSS y JavaScript (Fetch API), sin frameworks |
| Pruebas | JUnit 5, colección Postman, `curl` |

## Requisitos previos

- JDK 21 (`java -version`)
- Maven 3.9+ (o el Maven integrado de IntelliJ IDEA)
- MySQL 8 instalado **o** Docker
- Python 3 o cualquier servidor estático para el frontend (opcional)

## Estructura del proyecto

```
coworkhub/
├── pom.xml
├── README.md
├── docs/openapi.json                 (se genera con mvn test)
├── postman/coworkhub.postman_collection.json
├── scripts/concurrent-bookings.sh
├── frontend/                         (HTML, CSS, JS)
│   ├── index.html
│   ├── css/styles.css
│   └── js/ (api.js, app.js)
└── src/
    ├── main/java/com/coworkhub/
    │   ├── config/                   Clock, PasswordEncoder, OpenAPI, validación de configuración
    │   ├── security/                 JWT, filtros, roles, dueño del recurso
    │   ├── presentation/
    │   │   ├── controller/           endpoints REST
    │   │   └── dto/                  DTO de entrada y salida (records)
    │   ├── business/
    │   │   ├── service/ (+ impl/)    lógica de negocio (RN-01 a RN-13)
    │   │   └── exception/            excepciones propias y @RestControllerAdvice
    │   └── persistence/
    │       ├── entity/               entidades JPA
    │       └── repository/           repositorios Spring Data
    ├── main/resources/ (application.properties, application-demo.properties, import.sql)
    └── test/java/com/coworkhub/      pruebas de aceptación
```

## Preparar MySQL

**Opción A — MySQL instalado.** Como administrador:

```sql
CREATE DATABASE coworkhub CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'coworkhub'@'localhost' IDENTIFIED BY 'coworkhub';
GRANT ALL PRIVILEGES ON coworkhub.* TO 'coworkhub'@'localhost';
FLUSH PRIVILEGES;
```

**Opción B — Docker** (en Windows, en una sola línea sin las `\`):

```bash
docker run -d --name coworkhub-mysql \
  -e MYSQL_DATABASE=coworkhub -e MYSQL_USER=coworkhub -e MYSQL_PASSWORD=coworkhub \
  -e MYSQL_ROOT_PASSWORD=root -p 3306:3306 -v coworkhub-datos:/var/lib/mysql mysql:8.4
```

Espera a que `docker logs coworkhub-mysql` muestre `ready for connections`. Si el puerto 3306 está ocupado, usa
`-p 3307:3306` y cambia el puerto en `DB_URL`.

## Configuración mediante variables de entorno

Las credenciales **no** están en el código. Se leen de variables de entorno o de un archivo `.env` en la raíz del
proyecto (ignorado por Git). Copia `.env.example` a `.env` y completa los valores:

```
DB_USERNAME=tu_usuario_mysql
DB_PASSWORD=tu_contraseña_mysql
JWT_SECRET=una_clave_aleatoria_de_al_menos_32_caracteres
```

Guarda el `.env` en UTF-8. Opcionales:

| Variable | Por defecto | Uso |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/coworkhub?...` | URL de MySQL |
| `APP_TIMEZONE` | `America/Bogota` | Zona horaria del negocio |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5500,http://127.0.0.1:5500` | Orígenes permitidos para el frontend |

`DB_USERNAME`, `DB_PASSWORD` y `JWT_SECRET` son obligatorias: si faltan, la aplicación no arranca.

## Ejecutar el backend

```bash
mvn spring-boot:run
```

En IntelliJ: ejecutar `CoWorkHubApplication`. El servicio queda en `http://localhost:8080`.

Para reproducir los escenarios con tiempo controlado (RN-03 y RN-08) hay un perfil **demo** con el reloj fijo en
`2030-06-03T09:00`:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=demo
```

## Ejecutar el frontend

El frontend es estático y está separado del backend. Con el backend en marcha:

```bash
cd frontend
python3 -m http.server 5500
```

Abrir `http://localhost:5500`. (Si usas otro puerto, agrégalo en `CORS_ALLOWED_ORIGINS`.)

## Swagger UI

- Swagger UI: http://localhost:8080/doc/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs
- Para probar endpoints protegidos: `POST /auth/login`, copiar el `token` y pulsarlo en **Authorize**.
- `docs/openapi.json` se genera al ejecutar `mvn test` (prueba `exportOpenApiDocument`) o con
  `curl http://localhost:8080/v3/api-docs -o docs/openapi.json`.

## Roles

| Rol | Qué puede hacer |
|---|---|
| `ADMIN` | Todo. Es el único que crea, modifica o elimina catálogos (sedes, salas, equipamientos, servicios y planes). |
| `RECEPTIONIST` | Gestiona los miembros y todas las reservas. |
| `MEMBER` | Consulta catálogos y disponibilidad. Crea, ve, modifica y cancela **solo sus** reservas, y ve **solo su** consumo. |

Los empleados (ADMIN y RECEPTIONIST) no son miembros: no tienen plan, no reservan a su nombre y no consumen horas.

## Usuarios de prueba

| Usuario | Contraseña | Rol | Observación |
|---|---|---|---|
| `admin` | `admin123` | ADMIN | |
| `recepcion` | `recep123` | RECEPTIONIST | |
| `ana` | `ana123` | MEMBER | Ana Gómez, plan Básico (4 h/mes), miembro 1 |
| `carlos` | `carlos123` | MEMBER | Carlos Pérez, plan Profesional (30 h/mes), miembro 2 |

Los miembros Laura Díaz (3), Miguel Torres (4) y Sofía Rojas (5, suspendida) no tienen cuenta: reserva a su nombre
el ADMIN o el RECEPTIONIST.

## Endpoints principales

Salvo los públicos, todos llevan `Authorization: Bearer <token>`.

| Recurso | Rutas |
|---|---|
| Autenticación | `POST /auth/login`, `GET /auth/perfil`, `GET /actuator/health` |
| Catálogos | `/api/sedes`, `/api/salas` (`?sedeId=`), `/api/equipamientos`, `/api/servicios-adicionales`, `/api/planes` |
| Miembros | `/api/miembros` (`?nombre=&estado=`), `/{id}`, `/{id}/suspender`, `/{id}/activar`, `/{id}/consumo?mes=yyyy-MM` |
| Disponibilidad | `GET /api/disponibilidad?sedeId=&fecha=&horaInicio=&horaFin=` |
| Reservas | `/api/reservas`, `/{id}`, `/{id}/servicios`, `/{id}/confirmar`, `/{id}/cancelar`, `/{id}/completar` |

Ejemplo con `curl`:

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}' | sed -E 's/.*"token":"([^"]+)".*/\1/')
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/sedes
```

Todo error responde con el mismo cuerpo:

```json
{"error": "La sala ya está reservada en ese horario", "codigo": "RN-01", "timestamp": "2030-06-03T13:00:00Z"}
```

Códigos: `RN-xx` (regla de negocio, HTTP 409; `RN-13` en el 403), `VALIDATION_ERROR` (400), `UNAUTHORIZED` (401),
`NOT_FOUND` (404) e `INTERNAL_ERROR` (500).

## Decisiones de diseño

- **Reservas simultáneas (RN-01):** `create` bloquea primero la fila de la sala (`PESSIMISTIC_WRITE`) y trabaja con
  nivel `READ_COMMITTED`; así dos solicitudes para la misma sala se ejecutan una tras otra y la segunda recibe 409.
- **Hora actual (RN-03, RN-06, RN-08):** se inyecta un `Clock` (bean `@Primary`), nunca `LocalDateTime.now()`.
- **Consumo de horas (RF-10):** cuentan las reservas PENDING, CONFIRMED y COMPLETED según el mes de inicio, más las
  canceladas con cargo (RN-08 solo devuelve las horas cuando la cancelación no tiene cargo).
- **Costo (RN-07):** las horas incluidas del plan que aún no se usaron en el mes no se cobran; las excedentes valen
  `hourlyRate × (1 − overageDiscount/100)`. El cargo de cancelación es el 50 % de `roomCost`.
- **N+1:** los listados cargan sus relaciones con `@EntityGraph`; las relaciones son `LAZY`.

## Pruebas

Los 14 escenarios de aceptación están automatizados en `AcceptanceScenariosTest` (reloj fijo 2030-06-03T09:00):

```bash
mvn test
```

Requiere MySQL en marcha (la prueba recrea el esquema y recarga `import.sql`).

**Postman:** importar `postman/coworkhub.postman_collection.json`, arrancar el backend con el perfil `demo` y
ejecutar la colección completa con el Runner. **Concurrencia (escenario 13):** `scripts/concurrent-bookings.sh`
(requiere el perfil `demo`).

## Evidencias de funcionamiento

Guardar en `docs/evidencias/` y enlazar aquí, tras ejecutarlo:

- [ ] Captura de `mvn test` con los 14 escenarios en verde
- [ ] Captura de Swagger UI (`/doc/swagger-ui.html`)
- [ ] Captura de la ejecución de la colección Postman
- [ ] Capturas del frontend (login, reservas, disponibilidad)
