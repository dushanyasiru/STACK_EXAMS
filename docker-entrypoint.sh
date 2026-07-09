#!/bin/sh
# ============================================================
#  Container entrypoint (Vercel / any container host).
#
#  Rewrites SPRING_DATASOURCE_URL from Supabase's SESSION pooler
#  (port 5432 — hard cap of ~15 clients, which Vercel's many container
#  instances exhaust -> "max clients reached" and the whole app 500s)
#  to the TRANSACTION pooler (port 6543 — multiplexes clients, no
#  per-client cap). PgBouncer transaction mode doesn't support
#  server-side prepared statements, so prepareThreshold=0 is appended.
#  Both steps are no-ops if the URL already targets the transaction pooler.
# ============================================================
if [ -n "$SPRING_DATASOURCE_URL" ]; then
  case "$SPRING_DATASOURCE_URL" in
    *:5432*) SPRING_DATASOURCE_URL=$(printf %s "$SPRING_DATASOURCE_URL" | sed 's/:5432/:6543/') ;;
  esac
  case "$SPRING_DATASOURCE_URL" in
    *prepareThreshold*) ;;
    *\?*) SPRING_DATASOURCE_URL="${SPRING_DATASOURCE_URL}&prepareThreshold=0" ;;
    *)    SPRING_DATASOURCE_URL="${SPRING_DATASOURCE_URL}?prepareThreshold=0" ;;
  esac
  export SPRING_DATASOURCE_URL
fi

# Boot with the CDS archive (best-effort) + fast-start flags. Listen on $PORT
# (Vercel default 80). Absolute java path because the runtime doesn't inherit
# the image PATH; the flags/dir/jar match the training run so the archive loads.
exec /opt/java/openjdk/bin/java -XX:SharedArchiveFile=application.jsa \
  -XX:TieredStopAtLevel=1 -Dserver.port="${PORT:-80}" -jar app.jar
