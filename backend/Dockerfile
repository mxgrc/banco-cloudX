FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY backend/ .
RUN --mount=type=cache,target=/root/.m2 mvn -B package -DskipTests
ARG MODULE
RUN cp "$MODULE"/target/*-SNAPSHOT.jar /application.jar
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN groupadd --system banco && useradd --system --gid banco banco
COPY --from=build /application.jar /app/application.jar
USER banco
ENTRYPOINT ["java","-XX:MaxRAMPercentage=70","-jar","/app/application.jar"]
