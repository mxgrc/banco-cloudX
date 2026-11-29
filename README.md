# Banco Cloud X — Evaluación Parcial 5

Integración de streaming y analítica sobre el portal existente de beneficios: Java 17 / Spring Boot, Angular, JWT de Keycloak, PostgreSQL, Kafka y RabbitMQ.

## Ejecutar en Windows con Docker Desktop

Desde PowerShell, en la raíz del repositorio:

```powershell
git clone https://github.com/mxgrc/banco-cloudX.git
cd banco-cloudX
powershell -ExecutionPolicy Bypass -File .\scripts\initialize.ps1
docker compose config --quiet
docker compose up -d --build
docker compose ps
```

Si ya clonaste el repositorio, actualiza tu copia antes de ejecutar. En Linux/macOS usa `python3 scripts/initialize.py` para generar `.env`. No necesitas instalar Java, Maven ni Node para levantar el proyecto con Docker. Docker Desktop debe estar iniciado en modo contenedores Linux. Reserva aproximadamente 8 GB de RAM para el laboratorio completo; el primer build puede tardar varios minutos.

| Acceso local | Dirección / usuario |
|---|---|
| Portal Angular | http://localhost:4200 |
| Administrador del portal | `admin.demo`, clave `DEMO_ADMIN_PASSWORD` de `.env` |
| Cliente del portal | `cliente.demo`, clave `DEMO_CLIENT_PASSWORD` de `.env` |
| Keycloak | http://localhost:8080 / `bootstrap-admin`, `KC_ADMIN_PASSWORD` |
| Kafka UI | http://localhost:8090 |
| RabbitMQ Management | http://localhost:15672 / `banco`, `RABBITMQ_PASSWORD` |
| API de administración | http://localhost:8086/api/admin (requiere JWT ADMIN) |

Las claves se generan localmente. `.env` no se versiona. Estos puertos se publican exclusivamente en `127.0.0.1`; la configuración es un laboratorio local, no un despliegue público. No levantes al mismo tiempo el Compose antiguo de `backend/keycloak`, porque usa el mismo puerto 8080.

## Demostración funcional

1. Ingresar como `cliente.demo` y registrar el perfil si se solicita.
2. Ingresar como `admin.demo` en otra ventana privada. Aprobar al cliente en **Clientes**.
3. Crear un beneficio en **Beneficios**. Esta operación guarda un evento en `banco.beneficios.v1`.
4. El cliente se inscribe al beneficio. Se emite un evento a `banco.inscripciones.v1` y una tarea RabbitMQ.
5. El administrador abre **Analítica** y pulsa **Actualizar**. Debe observar actividad, inscripciones y notificaciones registradas.
6. Inspeccionar tópicos, réplicas, mensajes y grupos en Kafka UI; revisar la cola y DLQ en RabbitMQ Management.

Las notificaciones son registros persistentes de procesamiento; no se simula ni se afirma un envío de correo real. Analítica es eventualmente consistente: puede tardar segundos en reflejar una operación.

## Guías y evidencias

- [Matriz de rúbrica y arquitectura](docs/EP5_RUBRICA.md).
- [Pruebas y demostración paso a paso](docs/EP5_PRUEBAS.md).
- [Conexión PostgreSQL cloud](docs/EP5_CLOUD.md).
- [Estado de validación](docs/EP5_VALIDACION.md).
- [Workflow de compilación y pruebas](.github/workflows/ep5.yml).

La matriz relaciona los nueve indicadores de la rúbrica (100%) con su código y las pruebas correspondientes.

## Detener y conservar datos

```powershell
docker compose down
```

Los volúmenes conservan datos. `docker compose down -v` borra las bases y mensajes del laboratorio: úsalo solamente si deseas reiniciarlo completamente. Los usuarios del realm se importan al primer arranque; cambiar `.env` después no cambia las contraseñas ya persistidas en Keycloak.

## Desarrollo y pruebas sin Docker

Requiere JDK 17 y Node 24:

```powershell
cd backend
.\mvnw.cmd -B verify
cd ..\frontend
npm.cmd ci
npm.cmd test
npm.cmd run build
```

Las pruebas de mensajería levantan Kafka embebido y H2 automáticamente. No reemplazan la prueba del clúster Compose de tres brokers ni la conexión cloud real.
