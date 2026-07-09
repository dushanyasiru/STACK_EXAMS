# ============================================================
#  Dockerfile for Stack Exams (Online Examination System)
#  Completely separate service from the LMS - own image, own deploy.
#  Works on container hosts: Render, Google Cloud Run, Railway, Fly.io.
# ============================================================

# ---- Stage 1: build the React frontend (Vite) ----
FROM node:22-alpine AS frontend-build
WORKDIR /app/frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# ---- Stage 2: build the Spring Boot jar, embedding the built frontend as static resources ----
FROM maven:3.9-eclipse-temurin-17 AS backend-build
WORKDIR /app
COPY backend/pom.xml .
RUN mvn -q -e dependency:go-offline
COPY backend/src ./src
COPY --from=frontend-build /app/frontend/dist ./src/main/resources/static
RUN mvn -q -DskipTests package

# ---- Stage 3: small runtime image with just a JRE ----
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=backend-build /app/target/exams-0.0.1.jar app.jar

# Hosts inject the port to listen on via $PORT (Cloud Run/Render default 8080)
ENV PORT=8080
EXPOSE 8080

CMD ["sh", "-c", "/opt/java/openjdk/bin/java -Dserver.port=${PORT} -jar app.jar"]
