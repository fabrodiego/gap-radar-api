FROM node:20-alpine AS frontend
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
# o vite grava o build em ../backend/src/main/resources/static
RUN npm run build

FROM maven:3.9-eclipse-temurin-17 AS backend
WORKDIR /app
COPY backend/pom.xml backend/pom.xml
RUN mvn -q -f backend/pom.xml dependency:go-offline
COPY backend/src backend/src
COPY --from=frontend /app/backend/src/main/resources/static backend/src/main/resources/static
RUN mvn -q -f backend/pom.xml package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75" \
    RADAR_HOME=/app/home
RUN mkdir -p /app/home && chown 10001:10001 /app/home
COPY --from=backend /app/backend/target/*.jar app.jar
COPY --chown=10001:10001 perfil.exemplo.yaml empresas-*.txt /app/home/
USER 10001
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
