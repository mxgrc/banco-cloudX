# Estado de validación — EP5

Validación local ejecutada el 29 de noviembre de 2026 con JDK 17.0.21.1 y Node 24. Los resultados de GitHub Actions se registran por separado.

| Verificación | Estado |
|---|---|
| Angular build | Aprobado localmente |
| Angular tests | 2 pruebas aprobadas localmente |
| Contratos y outbox | 5 pruebas aprobadas localmente |
| Kafka embebido, dos grupos y DLT | 2 pruebas aprobadas localmente |
| Suite completa backend | 115 pruebas aprobadas, 0 fallos, 0 errores, 0 omitidas; Maven verify finalizó con código 0 |
| Compose de tres Kafka y tres RabbitMQ | Pendiente de ejecución |
| PostgreSQL cloud | Configuración y esquemas preparados; el estudiante conectará su base después, según su indicación |

El PostgreSQL local y H2 no se presentan como evidencia de conexión cloud. No se inventan capturas, métricas de carga ni resultados del clúster.
