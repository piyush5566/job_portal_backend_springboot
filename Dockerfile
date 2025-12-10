FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app

COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -q -e -DskipTests dependency:go-offline

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -q -DskipTests package
RUN find /app/target -name "*.jar" ! -name "*.original" -exec mv {} /app/target/app.jar \;

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

RUN groupadd --system appuser \
  && useradd --system --gid appuser --shell /usr/sbin/nologin --home-dir /app appuser

ENV SPRING_PROFILES_ACTIVE=docker

COPY --from=build /app/target/app.jar /app/app.jar
RUN chown -R appuser:appuser /app
EXPOSE 8080

USER appuser

ENTRYPOINT ["java","-jar","/app/app.jar"]

