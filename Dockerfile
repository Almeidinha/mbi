# syntax=docker/dockerfile:1
FROM maven:3.10.2-eclipse-temurin-25 AS build

WORKDIR /build
COPY pom.xml ./
COPY mbi-model/pom.xml mbi-model/pom.xml
COPY mbi-cube/pom.xml mbi-cube/pom.xml
COPY mbi-data/pom.xml mbi-data/pom.xml
COPY mbi-web/pom.xml mbi-web/pom.xml
COPY mbi-model/src mbi-model/src
COPY mbi-cube/src mbi-cube/src
COPY mbi-data/src mbi-data/src
COPY mbi-web/src mbi-web/src

# The context test needs MySQL; run verification separately against a test database.
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp package -DskipTests

FROM eclipse-temurin:25-jre-noble AS runtime

WORKDIR /app
RUN groupadd --system mbi && useradd --system --gid mbi --home-dir /app mbi
COPY --from=build --chown=mbi:mbi /build/mbi-web/target/mbi-web-0.0.1-SNAPSHOT.jar /app/app.jar
# Temporary bridge for the two project-local system dependencies. They are not
# added to BOOT-INF/lib by Maven; PropertiesLauncher makes them loadable here.
COPY --from=build --chown=mbi:mbi /build/mbi-data/src/main/resources/libs/openedge.jar /app/lib/openedge.jar
COPY --from=build --chown=mbi:mbi /build/mbi-cube/src/main/resources/JbcParser-1.0.jar /app/lib/JbcParser-1.0.jar

USER mbi
ENV SPRING_PROFILES_ACTIVE=docker SERVER_PORT=5000
EXPOSE 5000
ENTRYPOINT ["java", "-Dloader.path=/app/lib", "-cp", "/app/app.jar", "org.springframework.boot.loader.launch.PropertiesLauncher"]
