# MPAZ PRO 3.º — Backend

**Duoc UC | Desarrollo de Aplicaciones Móviles | Grupo 6**

API REST educativa para estudiantes de Tercero Básico de la Escuela Escritora Marcela Paz. Implementación Java/Spring Boot modular, con controladores, servicios, repositorios JPA, DTO, entidades y filtros de seguridad. PostgreSQL conserva los datos remotos. No se despliega como un conjunto de microservicios independientes.

Frontend: [AppMPAZPRO3_Grupo6_frontend](https://github.com/Tiema2005/AppMPAZPRO3_Grupo6_frontend).

## Arquitectura y entorno

```text
Android / Retrofit / OkHttp
          | HTTPS + cookie de sesión
          v
Caddy en EC2 Ubuntu -> Spring Boot (127.0.0.1:8080)
                                  | JPA
                                  v
                           PostgreSQL en RDS
```

Spring Boot 4.2.0 según compilación registrada; código compilado con release Java 17; servidor con Java 21. Maven y PostgreSQL. Las pruebas de contexto e integración usan H2 en memoria. El envío de códigos utiliza JavaMailSender/SMTP.

## Ejecución local

Clonar este repositorio y abrirlo en un IDE Java, con JDK compatible y Maven. Para reproducir las pruebas no se necesitan credenciales del RDS ni SMTP real:

```powershell
mvn clean verify
```

Si existe el wrapper del proyecto, también se puede usar `.\mvnw.cmd clean verify`. El JAR se genera en `target/mpaz-backend-0.0.1-SNAPSHOT.jar`.

Para ejecutar un servidor local, provisionar una base PostgreSQL **de desarrollo** independiente. Revisar `src/main/resources/application.properties` y suministrar la conexión por variables de entorno estándar de Spring Boot (`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`). No guardar secretos en archivos versionados. Para una base nueva y descartable exclusivamente se puede configurar `SPRING_JPA_HIBERNATE_DDL_AUTO=update` para generar el esquema de entidades; para producción se requiere revisar y aplicar migraciones controladas, no usar `create-drop`. El SQL de migración no sustituye un esquema inicial completo.

```powershell
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:5432/mpaz_dev"
$env:SPRING_DATASOURCE_USERNAME = "mpaz_dev"
$env:SPRING_JPA_HIBERNATE_DDL_AUTO = "update"
$pw = Read-Host "Contrasena de la BD de desarrollo" -AsSecureString
$env:SPRING_DATASOURCE_PASSWORD = [PSCredential]::new("mpaz_dev", $pw).GetNetworkCredential().Password
try {
    java -jar target/mpaz-backend-0.0.1-SNAPSHOT.jar
} finally {
    Remove-Item Env:SPRING_DATASOURCE_PASSWORD -ErrorAction SilentlyContinue
}
```

Ejemplo de configuración local propuesta, no ejecutada como parte de esta revisión documental. En otra terminal comprobar `curl.exe -i http://127.0.0.1:8080/api/estado`. Para la recuperación de contraseña, configurar `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, `MPAZ_MAIL_FROM` y las propiedades SMTP de autenticación y STARTTLS según proveedor. Sin correo configurado, recuperación responde 503. No usar credenciales reales en pruebas ni ejemplos públicos.

## Persistencia y migraciones

Entidades principales: `estudiantes`, `metas_estudio`, `progreso`, `progreso_detallado`, `codigo_recuperacion`, `invitacion_registro`.

- `sql/01_roles_y_apoderados.sql`: amplía el esquema anterior con roles y relación alumno-apoderado.
- `sql/02_recuperacion_contrasena.sql`: tabla de recuperación e índice de vencimiento.

- `sql/03_invitaciones_registro.sql`: tabla de invitaciones, restricciones e índice de vencimiento.

Las tres migraciones ya fueron aplicadas al RDS del laboratorio. **No volver a ejecutarlas allí.** En una copia de esquema antiguo, respaldar la base y aplicar en orden, verificando primero sus columnas y restricciones. El registro público crea estudiantes libremente y permite otros roles con invitación autorizada; el primer administrador se provisiona mediante una operación controlada por el responsable de la base de datos, no mediante un endpoint público.

## API REST

Base pública al 11-12-2026: `https://3-214-253-72.sslip.io`.

| Método y ruta | Función |
|---|---|
| `GET /api/estado` | Estado del servicio |
| `POST /api/estudiantes/registro` | Registrar cuenta por rol |
| `POST /api/estudiantes/login` | Iniciar sesión |
| `GET /api/estudiantes/perfil` | Consultar perfil |
| `PUT /api/estudiantes/perfil` | Editar nombre |
| `POST /api/estudiantes/logout` | Cerrar sesión |
| `POST /api/estudiantes/recuperacion/solicitar` | Solicitar código |
| `POST /api/estudiantes/recuperacion/confirmar` | Cambiar contraseña |
| `GET, POST /api/metas` | Listar y crear metas |
| `GET, PUT, DELETE /api/metas/{id}` | Consultar, actualizar y eliminar meta |
| `GET, POST /api/progreso` | Listar y guardar progreso |
| `GET /api/progreso/asignatura/{asignatura}` | Consultar por asignatura |
| `GET, PUT /api/progreso/{id}` | Consultar y actualizar progreso |
| `GET, PUT /api/progreso/detalle` | Consultar y guardar progreso detallado |
| `GET /api/roles/yo` | Identidad y rol actuales |
| `GET /api/roles/usuarios` | Listar usuarios (administrador) |
| `POST /api/roles/usuarios` | Crear cuenta (administrador, 201) |
| `POST /api/roles/invitaciones` | Crear invitación (administrador, 201) |
| `PUT /api/roles/usuarios/{id}/rol` | Cambiar rol (administrador) |
| `GET /api/roles/alumnos` | Listar alumnos autorizados |
| `GET /api/roles/alumnos/{id}/progreso` | Consultar progreso autorizado |
| `PUT /api/roles/alumnos/{id}/apoderado` | Vincular o desvincular apoderado (administrador) |

### Contratos principales

Los cuerpos se envían como JSON. Tras `login`, conservar la cookie de sesión para las operaciones privadas.

| Operación | Campos JSON |
|---|---|
| Registro | `nombre`, `correo`, `contrasena`, `rol` (opcional), `codigoInvitacion` (según rol) |
| Crear usuario autorizado | `nombre`, `correo`, `contrasena`, `rol` |
| Crear invitación | `correo`, `rol`; devuelve `codigo`, `correo`, `rol`, `venceEn` |
| Login | `correo`, `contrasena` |
| Actualización de perfil | `nombre` |
| Solicitud de recuperación | `correo` |
| Confirmación | `codigo`, `nuevaContrasena` |
| Crear meta | `titulo`, `descripcion` |
| Editar meta | `titulo`, `descripcion`, `completada` |
| Guardar progreso | `asignatura`, `ejerciciosRespondidos`, `respuestasCorrectas` |
| Actualizar progreso | `ejerciciosRespondidos`, `respuestasCorrectas` |
| Guardar detalle | `datosJson` |
| Cambiar rol | `rol` |
| Vincular apoderado | `apoderadoId` (null para desvincular) |

## Roles y seguridad

| Rol | Acceso diferenciado |
|---|---|
| ESTUDIANTE | Datos propios; no puede listar alumnos desde el módulo de roles. |
| DOCENTE | Alumnos del mismo curso y su progreso. |
| APODERADO | Alumnos vinculados y su progreso. |
| ADMINISTRADOR | Usuarios, creación de cuentas e invitaciones, modificación de roles, vinculación de apoderados y progreso de alumnos. |

Autenticación mediante sesión HTTP (no JWT), BCrypt para contraseñas, renovación del ID de sesión al iniciar sesión e invalidación de sesiones anteriores tras recuperación. Los códigos de recuperación se generan mediante SecureRandom, se almacenan como SHA-256, vencen a los 10 minutos y son de un solo uso. La solicitud se limita a una cada 90 segundos por cuenta.

El filtro de recuperación usa ventanas de 60 segundos, con límites de 10 solicitudes y 20 confirmaciones por IP, y 60 solicitudes y 120 confirmaciones globales por instancia. Responde 429 y `Retry-After: 60` al superar los límites. Caddy sobrescribe `X-MPAZ-Client-IP`; el backend confía en este encabezado solo cuando la conexión procede de loopback. Mantener el puerto 8080 no expuesto directamente a Internet.

Las invitaciones para roles privilegiados caducan en 30 minutos, se vinculan al correo y rol, se almacenan con hash SHA-256 y se consumen una sola vez. La creación directa y la generación de invitaciones exigen sesión administrativa. Los códigos se comparten por canal privado, no se envían automáticamente por correo.

## Despliegue académico y operación

EC2 Ubuntu ejecuta el servicio systemd `mpaz-backend`, con JAR `/home/ubuntu/mpaz-backend.jar`. Caddy expone HTTPS; las credenciales de PostgreSQL y SMTP se suministran al servicio mediante archivos de entorno privados. La Elastic IP 3.214.253.72 se mantuvo tras detener/iniciar EC2. No liberarla mientras se utilice el APK. Verificar presupuesto, estado de EC2/RDS y dirección antes de la defensa. No cambiar DNS o detener servicios sin planificar la actualización del APK.

Configuración Caddy registrada:

```caddyfile
3-214-253-72.sslip.io {
    reverse_proxy 127.0.0.1:8080 {
        header_up X-MPAZ-Client-IP {remote_host}
    }
}
```

Para actualizar el JAR, comprobar SHA-256, respaldar el artefacto anterior y la configuración, detener el servicio, instalar, iniciar y verificar endpoints. No repetir las migraciones ya aplicadas. Restaurar el respaldo si falla el arranque. No se publican credenciales ni archivos de claves.

## Pruebas y evidencias (11-12-2026)

| Suite | Aprobadas |
|---|---:|
| Seguridad de controladores | 8 |
| Contexto Spring Boot | 1 |
| Recuperación y sesiones | 8 |
| Límite de recuperación | 5 |
| Aislamiento de estudiantes | 8 |
| Registro por roles e invitaciones | 6 |
| **Total** | **36** |

0 fallos, 0 errores, 0 omitidas. `mvn clean verify`: BUILD SUCCESS. Informes en `target/surefire-reports/`.

En AWS se comprobó HTTPS 200, endpoint privado sin sesión 401, autenticación de los cuatro roles, recuperación real por Gmail, límites HTTP 429 (solicitud 11 y confirmación 21 aun alterando el encabezado del cliente), CRUD de metas y aislamiento HTTP 404. Las pruebas de confirmación de límites utilizaron cuerpos inválidos, sin cambiar datos. Se eliminó la meta de prueba.

El 11-12-2026 se verificó la integridad del JAR transferido, se respaldó PostgreSQL y se aplicó la migración 03. Se observaron 19 usuarios existentes antes del nuevo despliegue. El servicio respondió por HTTPS y las rutas GET /api/roles/yo, POST /api/roles/usuarios y POST /api/roles/invitaciones devolvieron 401 sin sesión. El equipo confirmó el registro y creación de cuentas por rol desde el APK. Respaldo privado: `/var/backups/mpaz/registro_roles_20261211_145815` (catálogo comprobado, restauración completa no ensayada).

## Limitaciones

Servicio académico de una instancia, sujeto al presupuesto y conservación de recursos del laboratorio. Los contadores de recuperación se reinician con el proceso y no son distribuidos. Quedan por revisar la concurrencia de solicitudes de recuperación y las diferencias de tiempo de respuesta entre cuentas existentes e inexistentes. No equivale a una auditoría integral. Las comprobaciones físicas fueron reportadas por el equipo; no constituyen una auditoría integral.

## Equipo

Emanuel Toledo · Felipe Escobar · Ervin Millanguir. Las contribuciones y actividades se conservan en el historial de GitHub y en el registro de gestión del equipo.
