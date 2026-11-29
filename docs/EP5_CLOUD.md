# PostgreSQL cloud y cierre del requisito

La conexión cloud no se prueba con H2 ni con el PostgreSQL de Compose. Esta entrega incluye una configuración reproducible para una PostgreSQL externa (por ejemplo RDS), pero necesita un endpoint y credenciales válidos. No se ha creado infraestructura pagada.

1. Preparar bases separadas `beneficios`, `usuarios`, `inscripciones`, `analitica` y `mensajeria` en la instancia cloud. Restringir el acceso de red al origen de los servicios.
2. Aplicar `infra/postgres/beneficios.sql`, `usuarios.sql` e `inscripciones.sql` en su base respectiva.
3. Aplicar `backend/eventos/src/main/resources/messaging-schema.sql` en beneficios, inscripciones, analitica y mensajeria. Los `CREATE TABLE IF NOT EXISTS` sirven para una base nueva; no sustituyen migraciones revisadas cuando una base existente tiene un esquema diferente.
4. En `.env` local agregar `CLOUD_DB_USERNAME`, `CLOUD_DB_PASSWORD` y las cinco URLs: `BENEFICIOS_DB_URL`, `USUARIOS_DB_URL`, `INSCRIPCIONES_DB_URL`, `ANALITICA_DB_URL`, `MENSAJERIA_DB_URL`.
5. Usar URLs JDBC con TLS, por ejemplo `jdbc:postgresql://HOST:5432/beneficios?sslmode=verify-full&sslrootcert=/certs/root.crt`. Montar la CA oficial del proveedor mediante un override local no versionado en los servicios que la necesitan. No sustituirla por un certificado inventado ni desactivar la validación.
6. Ejecutar `docker compose -f compose.yaml -f compose.cloud.yaml up -d --build`. El override exige las variables, usa `ddl-auto=validate` y desactiva creación automática de tablas. PostgreSQL local sigue sirviendo a Keycloak.
7. Repetir el flujo de beneficios e inscripción. Verificar las filas en la base remota y capturar el resultado sin claves, JWT ni información sensible.

Antes de afirmar este indicador como comprobado, guardar evidencia de: conexión TLS al endpoint real, estado saludable de los servicios, inserciones remotas, outbox y consumo, y persistencia después de reiniciar las aplicaciones. Una configuración correcta por sí sola no demuestra que la conexión al proveedor esté disponible.

El laboratorio conserva Keycloak local. Para usar el IDaaS desplegado, alinear `KEYCLOAK_ISSUER`, `KEYCLOAK_JWKS`, clientId, audience, redirects y la configuración pública Angular con el mismo realm. Nunca poner client secrets en Angular.
