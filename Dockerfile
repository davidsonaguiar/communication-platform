# ==============================================================================
# Stage 1: Build do projeto multi-módulo Maven usando o Maven Wrapper (./mvnw)
# ==============================================================================
FROM eclipse-temurin:25-jdk-alpine AS builder
WORKDIR /workspace

ARG MODULE_NAME

# Copia o Maven Wrapper e os POMs primeiro para aproveitar o cache do Docker
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY common/pom.xml common/
COPY order-service/pom.xml order-service/
COPY outbox-relay-service/pom.xml outbox-relay-service/
COPY notification-service/pom.xml notification-service/

RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

# Copia o código-fonte e empacota apenas o módulo alvo e o common
COPY common/src common/src
COPY ${MODULE_NAME}/src ${MODULE_NAME}/src

RUN ./mvnw clean package -pl ${MODULE_NAME} -am -DskipTests -B

# ==============================================================================
# Stage 2: Imagem final enxuta (Runtime)
# ==============================================================================
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app

ARG MODULE_NAME

RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

COPY --from=builder /workspace/${MODULE_NAME}/target/*.jar app.jar

ENTRYPOINT ["java", "-XX:+UseZGC", "-jar", "app.jar"]