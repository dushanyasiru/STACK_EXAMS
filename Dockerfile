# ============================================================
#  Dockerfile for Stack Exams (Online Examination System)
#  Completely separate service from the LMS - own image, own deploy.
#
#  Vercel (Container / Fluid) uses this file directly. Vercel gives a
#  container ~15s to open its port on cold start, so we build a CDS
#  (Class Data Sharing) archive + use fast-startup flags to boot fast
#  enough. The server listens on $PORT (Vercel default 80).
#  Also works on other container hosts (Render, Cloud Run, Railway) —
#  they inject their own $PORT too.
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

# ---- Stage 3: runtime with a prebuilt CDS archive for fast startup ----
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=backend-build /app/target/exams-0.0.1.jar app.jar

# Extract the app, then do a CDS "training run". The training run and the
# runtime CMD run from the SAME working dir (/app/application), with the SAME
# jar, archive (application.jsa) and JVM flags — a dynamic CDS archive is keyed
# to all of those, so any mismatch makes it silently not load. bootstrap-mode=lazy
# + spring.context.exit=onRefresh let the context refresh and exit cleanly with no
# database at build time, producing a valid archive. `; true` keeps the build
# green even if the training run can't complete (CDS is a best-effort optimization;
# the runtime loads the archive with -XX:SharedArchiveFile, which no-ops if absent).
RUN /opt/java/openjdk/bin/java -Djarmode=tools -jar app.jar extract --destination application
WORKDIR /app/application
RUN /opt/java/openjdk/bin/java -XX:ArchiveClassesAtExit=application.jsa \
      -XX:TieredStopAtLevel=1 \
      -Dspring.data.jpa.repositories.bootstrap-mode=lazy \
      -Dspring.context.exit=onRefresh -jar app.jar ; true

# Entrypoint rewrites SPRING_DATASOURCE_URL to Supabase's transaction pooler
# (6543) so Vercel's many container instances don't exhaust the session pooler's
# client cap, then boots with the CDS archive + fast-start flags.
COPY docker-entrypoint.sh ./entrypoint.sh

EXPOSE 80

CMD ["sh", "/app/application/entrypoint.sh"]
