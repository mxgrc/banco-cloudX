# Estado de validación — EP5

Validación local ejecutada el 29 de noviembre de 2026 con JDK 17.0.21.1 y Node 24.

| Verificación | Resultado observado |
|---|---|
| Suite completa backend (`verify`) | **120 pruebas, 0 fallos, 0 errores, 0 omitidas**; compilación y empaquetado aprobados |
| Contratos y outbox | 5 pruebas aprobadas, incluidas atomicidad y rollback |
| Kafka embebido, dos grupos y DLT | 2 pruebas aprobadas |
| Tres brokers Kafka + ZooKeeper | 1 prueba aprobada: RF 3, ISR 3, balanceo sin asignaciones duplicadas; tras detener un broker ISR 2 y escritura confirmada en las tres particiones |
| Permisos del administrador de mensajería | 4 pruebas aprobadas: 401, 403, scope, filtro de tópicos y validación de entradas |
| Angular | Build y 2 pruebas aprobados |
| Configuración Compose local y cloud | `docker-compose config --quiet` aprobado para ambos archivos; no equivale a arrancar contenedores |
| Arranque Compose y E2E completo | **Pendiente**: este entorno no dispone de motor Docker |
| GitHub Actions | **Bloqueado antes de iniciar** por facturación de la cuenta; ningún job llegó a ejecutar pruebas |
| PostgreSQL cloud | Configuración y esquemas preparados; el estudiante conectará su base después, según su indicación |

El detalle de las 120 pruebas está en [evidence/backend-tests.json](evidence/backend-tests.json), extraído de los reportes reales de Surefire. Los reportes XML se regeneran con `mvnw verify`.

[Primera ejecución de GitHub Actions](https://github.com/mxgrc/banco-cloudX/actions/runs/46321358017): GitHub informó “The job was not started because your account is locked due to a billing issue.” El job Compose quedó omitido. Esto no es un fallo de los tests locales ni demuestra que el clúster Compose funcione; su ejecución sigue pendiente.

Durante pruebas de errores aparecen logs de restricciones SQL duplicadas y de brokers al apagarse. Los resultados se determinan por las aserciones y reportes de las suites, que finalizaron sin errores.

No se afirma haber ejecutado RabbitMQ real, el login completo con los contenedores, pruebas de saturación ni conexión cloud. Las instrucciones y el script E2E están preparados para hacer esas comprobaciones sobre Docker Desktop. No se inventaron capturas ni métricas.
