# Backend image for Render (render.yaml). Build the jar with the Gradle wrapper, then run it on a JRE
# with Class Data Sharing (CDS): without it Spring Boot took ~3 min to start on Render's Free instance
# (0.1 CPU, where the backend ran until 2026-10-19); on 0.5c-512mb it still shortens every deploy.
# Tests don't run here (they need Postgres): `./gradlew test` before pushing.

FROM eclipse-temurin:21-jdk-noble AS build
WORKDIR /app
# Wrapper and build scripts first, so the dependency download is cached while only src/ changes
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
RUN ./gradlew --no-daemon dependencies > /dev/null
COPY src src
RUN ./gradlew --no-daemon bootJar -x test \
    && find build/libs -name "*.jar" ! -name "*-plain.jar" -exec cp {} app.jar \; \
    && java -Djarmode=tools -jar app.jar extract --destination extracted

FROM eclipse-temurin:21-jre-noble
WORKDIR /app
RUN useradd --system --uid 10001 app && chown app /app
COPY --from=build --chown=app /app/extracted ./
USER app
# Render's 0.5c-512mb instance (render.yaml) has 512 MB and half a CPU: cap the heap below the container
# limit, use the single-threaded GC, keep non-heap memory small and JIT with C1 only (less CPU at startup).
# Override with JAVA_TOOL_OPTIONS.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:MaxMetaspaceSize=160m -XX:ReservedCodeCacheSize=64m -Xss512k"
# CDS training run: starts the context and exits, recording the loaded classes. No database at build
# time, so Flyway is off and Hibernate doesn't read JDBC metadata.
RUN java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh \
    -Dspring.flyway.enabled=false \
    -Dspring.jpa.hibernate.ddl-auto=none \
    -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
    -Dspring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect \
    -Dspring.datasource.hikari.initialization-fail-timeout=-1 \
    -Dsync.run-on-startup=false \
    -jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:SharedArchiveFile=app.jsa", "-jar", "app.jar"]
