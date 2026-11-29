# EP5 — Matriz de trazabilidad

Fuente: `EP5_DSY1107_Estudiante_encargo(2).pdf`, Desarrollo Cloud Native I, DSY1107. Encargo en parejas; ponderación de la evaluación: 12%. El sistema existente es el portal de beneficios de Banco Cloud X; los nuevos eventos se conectan a sus operaciones reales.

## Indicadores

| Indicador | Puntos impresos | Implementación | Evidencia |
|---|---:|---|---|
| Configuración completa del cliente Kafka | 12 | `backend/eventos/src/main/resources/application-messaging.yml`; bootstrap, serializers, acks=all, idempotencia, offsets manuales, concurrencia | Build + KafkaFlowTest + Compose |
| Productores y consumidores en dos tópicos con DTO | 12 | BeneficioEvent, InscripcionEvent, EventPublisher, EventListeners | KafkaFlowTest, flujo portal → analítica |
| Microservicio administrador Kafka | 6 | `ms-mensajeria-admin`: crear, listar, describir, actualizar y borrar tópicos | API ADMIN y prueba E2E |
| Productores bien implementados | 14 | BeneficioService / InscripcionService → outbox SQL → KafkaTemplate | OutboxTransactionTest, EventContractTest |
| Consumidores y dominio separados | 14 | EventListeners valida/deserializa; AnalyticsService aplica persistencia y analítica | Métodos separados y pruebas del flujo |
| Manejo de errores | 12 | EventCodec, DefaultErrorHandler, DLT, logs con topic/partition/offset; outbox y DLQ RabbitMQ | Mensajes defectuosos en pruebas embebidas y E2E |
| Retención, cleanup, particiones y réplicas | 12 | MessagingConfiguration, tres brokers en Compose, API de actualización | Describe de tópicos y Kafka UI |
| Consumer groups, balanceo y resiliencia | 12 | `banco-analitica-v1`, `banco-auditoria-v1`, concurrencia configurable; deduplicación SQL | KafkaFlowTest, KafkaClusterTest (balanceo y caída de broker), inspección de miembros/lag, escalado manual |
| Administración replicable de tópicos/grupos | 6 | KafkaController + Compose + comandos documentados | E2E CRUD, describe grupos/offsets/lag |
| **Total** | **100** | Nueve indicadores | Ver estado de validación |

No se asigna una nota ni se afirma cumplimiento verificado de un requisito que no se haya probado. Consultar EP5_VALIDACION.md para el estado real.

## Arquitectura

```mermaid
flowchart TD
    UI["Angular + Keycloak"] --> BFF["BFF con JWT"]
    BFF --> Negocio["Usuarios, beneficios e inscripciones"]
    Negocio --> SQL["PostgreSQL + outbox"]
    SQL --> Kafka["Kafka: beneficios e inscripciones"]
    SQL --> Rabbit["RabbitMQ: notificaciones"]
    Kafka --> Analitica["Analítica y auditoría"]
    Rabbit --> Bandeja["Bandeja persistente / DLQ"]
    Analitica --> Panel["Panel administrativo"]
```

El administrador de mensajería expone APIs con rol ADMIN. La interfaz conserva el login OIDC con Authorization Code + PKCE S256 y el interceptor JWT. Cada servicio valida firma RS256, issuer, expiración, audience y scope; los controladores exigen el rol adecuado.

## Diseño de tópicos

| Tópico | Clave | Particiones | Réplicas / min ISR | Retención | Cleanup |
|---|---|---:|---|---|---|
| `banco.beneficios.v1` | beneficioId | 3 | 3 / 2 | 7 días | delete |
| `banco.inscripciones.v1` | beneficioId | 6 | 3 / 2 | 30 días | delete |
| `banco.beneficios.v1.DLT` | clave original | 3 | 3 / 2 | 30 días | delete (default broker) |
| `banco.inscripciones.v1.DLT` | clave original | 6 | 3 / 2 | 30 días | delete (default broker) |

La mayor cantidad de particiones de inscripciones admite mayor paralelismo en el flujo de mayor volumen. El catálogo tiene menor volumen. Los eventos se conservan como historial durante ventanas distintas; no se usa compactación en los tópicos de negocio porque eliminaría cambios que alimentan los contadores. Estos valores son decisiones del prototipo, no cifras dadas por la rúbrica.

La clave por beneficio agrupa sus eventos en una partición de cada tópico. El orden de Kafka se limita a la partición y al orden de publicación; no existe orden global entre tópicos. Aumentar particiones cambia la distribución de claves. Con tres réplicas y min ISR 2 se admite la caída de un broker para escritura; dos brokers caídos bloquean escritura hasta recuperar quórum. Los tres brokers viven en una sola máquina: no toleran la pérdida del host.

## Entrega y procesamiento

- La transacción de negocio inserta en `event_outbox` antes del commit. Un rollback elimina también el evento pendiente.
- OutboxRelay recupera filas pendientes con `FOR UPDATE SKIP LOCKED`. Kafka y RabbitMQ mantienen marcas de confirmación separadas; un fallo deja pendiente la entrega.
- Kafka utiliza JSON generado desde records Java validados. StringSerializer/StringDeserializer transportan ese JSON; no se aceptan nombres de clases arbitrarios desde headers.
- `acks=all`, idempotencia del productor y offsets posteriores al procesamiento reducen pérdida. La semántica del flujo completo es **al menos una vez**, no exactly-once.
- `processed_events` tiene clave `(event_id, consumer_name)`. `notifications` tiene clave `event_id`. PostgreSQL `ON CONFLICT DO NOTHING` evita contar dos veces cuando se reentrega.
- Analítica y auditoría tienen grupos distintos; cada uno recibe el flujo completo. Réplicas de `ms-analitica` comparten esos grupos y se reparten las particiones. La concurrencia por listener es 3 por defecto.
- Mensajes inválidos se desvían a DLT; los errores transitorios tienen dos reintentos de un segundo antes de recuperación. La publicación DLT debe confirmarse antes de dar el mensaje por recuperado.
- Cada grupo puede enviar su propia copia defectuosa a DLT; los headers permiten identificar el origen.
- RabbitMQ usa tres nodos y colas quorum durables. Publisher confirms + mandatory/returns detectan mensajes no enrutados. El consumidor registra una notificación, reintenta tres intentos totales y luego rechaza hacia DLX/DLQ.

## Otros requisitos formales

| Requisito | Solución / límite |
|---|---|
| Varios microservicios Java / Spring Boot | Se preservan usuarios, beneficios, inscripciones y BFF; se agregan analítica y administrador |
| Angular modular y funcional | Se preservan las vistas y se agrega Analítica ADMIN |
| Base de datos cloud | URLs externas, esquema SQL y override cloud preparados; requiere conexión real del estudiante |
| JWT IDaaS | Keycloak, PKCE y validación por servicio, sin contraseñas de usuarios en servicios de negocio |
| RabbitMQ productores/consumidores y DLQ | OutboxRelay, EventListeners.notification y Declarables |
| CRUD colas/exchanges/bindings | RabbitController, nombres acotados a `banco.*`; borrado de cola exige vacía y sin consumidores |
| Compose RabbitMQ cluster | rabbit1/rabbit2/rabbit3, descubrimiento classic_config y cookie compartida local |
| Compose ZooKeeper + brokers + UI | ZooKeeper, kafka1/kafka2/kafka3, Kafka UI |
| Higiene del repositorio | .gitignore, .dockerignore, .env.example; no se suben builds, dependencias ni claves |

## Referencias técnicas

- https://docs.spring.io/spring-kafka/reference/3.3/kafka/annotation-error-handling.html
- https://docs.spring.io/spring-kafka/reference/kafka/serdes.html
- https://www.rabbitmq.com/docs/cluster-formation
- https://www.rabbitmq.com/docs/quorum-queues
