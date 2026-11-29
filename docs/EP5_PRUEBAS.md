# EP5 — Procedimiento de pruebas y evidencias

## Pruebas automatizadas

Desde `backend`, `mvnw.cmd -B verify` (Linux: `bash mvnw -B verify`). Desde `frontend`, `npm ci`, `npm test` y `npm run build`.

Las nuevas suites comprueban contratos y validación, rollback del outbox, rechazo de publicación sin transacción, recepción de ambos tópicos por grupos independientes y continuidad después de un mensaje defectuoso con DLT. KafkaFlowTest usa un broker KRaft **solo para las pruebas de contratos y errores**. KafkaClusterTest levanta tres brokers con ZooKeeper, verifica tres réplicas e ISR, asignaciones disjuntas dentro del mismo grupo y continuidad de escritura después de detener un broker. El despliegue solicitado también usa tres brokers con ZooKeeper.

Con Compose levantado y Node 24 instalado, desde la raíz:

```powershell
cd frontend
npm.cmd ci
npx.cmd playwright install chromium
cd ..
node frontend/e2e/ep5-smoke.mjs
```

Ejecutar esta prueba sobre un laboratorio nuevo: registra y aprueba al cliente demo, crea beneficios e inscripción, verifica JWT 401/403, analítica, grupos/lag, CRUD de tópicos y componentes RabbitMQ, y envía mensajes defectuosos deliberados para comprobar DLT/DLQ. El script no imprime tokens ni claves. Si el usuario demo ya está aprobado o tiene datos anteriores, seguir la demostración manual o usar un laboratorio nuevo; no borrar datos que quieras conservar.

GitHub Actions ejecuta compilación y tests, y después un job con el Compose real. Los reportes se guardan como artifacts `resultados-unitarios` y `evidencia-compose`. Un workflow creado no significa que haya terminado correctamente: consultar el resultado de cada ejecución.

## Capturas para entregar

| Evidencia | Acción | Resultado esperado |
|---|---|---|
| Compilación | Maven verify y Angular build | Todos los módulos SUCCESS, sin errores |
| Infraestructura | `docker compose ps` | Tres Kafka y tres Rabbit saludables, servicios en ejecución |
| Kafka | Kafka UI → Topics | Dos tópicos de negocio, DLT, particiones y réplicas |
| Publicación | Crear beneficio e inscribir cliente | JSON con UUID de evento, versión y datos tipados |
| Consumidores | Kafka UI → Consumer groups | Grupos analitica y auditoria, asignaciones y lag |
| Analítica | Portal → Analítica → Actualizar | Totales y beneficio inscrito; notificación registrada |
| Error Kafka | Publicar JSON inválido en UI | Mensaje en DLT con headers y consumidor sigue procesando |
| Error RabbitMQ | Publicar JSON inválido con routing key `inscripcion.creada` | Reintentos en logs y mensaje en DLQ |
| Administración | CRUD de tópico temporal y cola/exchange/binding temporales | Recursos aparecen, cambian y se eliminan |
| Cloud | Flujo con override cloud | Filas reales en PostgreSQL remoto y persistencia |

Las capturas deben tomarse durante la ejecución real. No sustituirlas por imágenes o métricas simuladas.

## Inspeccionar clúster y grupos

```powershell
docker compose exec rabbit1 rabbitmqctl cluster_status
docker compose exec kafka1 kafka-topics --bootstrap-server kafka1:9092 --describe
docker compose exec kafka1 kafka-consumer-groups --bootstrap-server kafka1:9092 --describe --group banco-analitica-v1
docker compose exec kafka1 kafka-consumer-groups --bootstrap-server kafka1:9092 --describe --group banco-auditoria-v1
docker compose logs --tail 100 ms-analitica ms-beneficios ms-inscripciones
```

Para demostrar balanceo, `docker compose up -d --scale ms-analitica=2 --no-recreate ms-analitica`. Observar cambios de miembros y asignaciones en Kafka UI; crear nuevas operaciones y comprobar que los contadores no se duplican. Volver con `--scale ms-analitica=1`. Los consumidores pueden quedar ociosos si hay más consumidores que particiones.

Para demostrar tolerancia a un broker caído: `docker compose stop kafka3`, crear una operación y comprobar que los eventos continúan con ISR 2; recuperar con `docker compose start kafka3`. Esperar ISR 3 antes de otra prueba. Una caída de dos brokers debe impedir confirmar nuevas publicaciones; el evento debe quedar en outbox y llegar al recuperarlos.

## API de administración

Todas las operaciones requieren un access token válido de un usuario ADMIN y scope `banco-cloud-access`. Usar un cliente REST local con Bearer Token; no pegar JWT en documentación ni capturas. Base: `http://localhost:8086`.

| Método | Ruta | Body / propósito |
|---|---|---|
| GET | /api/admin/kafka/topics | Lista nombres `banco.*` |
| POST | /api/admin/kafka/topics | `{"name":"banco.prueba","partitions":3,"replicas":3,"retentionMs":86400000,"cleanupPolicy":"delete"}` |
| GET | /api/admin/kafka/topics/banco.prueba | Particiones, líder, réplicas, ISR y configs |
| PATCH | /api/admin/kafka/topics/banco.prueba | `{"partitions":6,"retentionMs":172800000,"cleanupPolicy":"delete"}` |
| DELETE | /api/admin/kafka/topics/banco.prueba | Elimina el tópico temporal |
| GET | /api/admin/kafka/groups | Lista grupos `banco-*` |
| GET | /api/admin/kafka/groups/banco-analitica-v1 | Miembros, asignaciones, offsets y lag |
| POST | /api/admin/rabbit/queues | `{"name":"banco.prueba"}` |
| GET / DELETE | /api/admin/rabbit/queues/banco.prueba | Inspección / borrado de cola vacía y sin consumidores |
| POST | /api/admin/rabbit/exchanges | `{"name":"banco.prueba","type":"direct"}` |
| DELETE | /api/admin/rabbit/exchanges/banco.prueba | Elimina exchange temporal |
| POST / DELETE | /api/admin/rabbit/bindings | `{"queue":"banco.prueba","exchange":"banco.prueba","routingKey":"test"}` |

Kafka no permite reducir particiones; el API devuelve conflicto. Cambiar el factor de replicación de un tópico existente requiere una reasignación Kafka planificada; no se presenta como una modificación de configuración simple. El administrador permite definir réplicas al crear, aumentar particiones y cambiar retención/cleanup. No borrar los tópicos de negocio durante la demostración.

## Recuperación y límites

- RabbitMQ vacío/no enrutado: la marca outbox queda pendiente; reparar el binding y esperar reenvío.
- Kafka o RabbitMQ caído: reiniciar broker, observar outbox y lag. Una fila reenviada no debe incrementar dos veces los agregados.
- DLT/DLQ: inspeccionar la causa, corregir el productor; reprocesar manualmente con el mismo eventId cuando corresponda. No hay botón automático de reenvío incluido.
- Outbox y registros deduplicados se conservan para evidencia. Antes de operación prolongada definir archivado/limpieza; no borrar outbox pendiente.
- No se envían correos reales ni se implementan transferencias bancarias ajenas al caso de beneficios ya existente.
