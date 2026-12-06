# syntax=docker/dockerfile:1
FROM scratch AS maven-cache

FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /workspace
ENV MAVEN_USER_HOME=/workspace/.m2
ENV MAVEN_OPTS=-Dmaven.repo.local=/workspace/.m2/repository
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN --mount=type=bind,from=maven-cache,target=/maven-cache \
    if [ -d /maven-cache/repository ]; then mkdir -p .m2 && cp -r /maven-cache/wrapper .m2/ && exit 0; fi; \
    for attempt in 1 2 3 4 5; do \
      ./mvnw -B -q dependency:go-offline && exit 0; sleep $((attempt * 20)); \
    done; exit 1
COPY src src
RUN --mount=type=bind,from=maven-cache,target=/maven-cache \
    if [ -d /maven-cache/repository ]; then export MAVEN_OPTS="$MAVEN_OPTS -Dmaven.repo.local.tail=/maven-cache/repository"; fi; \
    ./mvnw -B -q package -DskipTests \
 && java -Djarmode=tools -jar target/app.jar extract --destination app

FROM eclipse-temurin:25-jre-alpine
RUN apk upgrade --no-cache && addgroup -S app && adduser -S app -G app
USER app
WORKDIR /app
COPY --from=build /workspace/app ./
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
