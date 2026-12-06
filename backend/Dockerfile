# syntax=docker/dockerfile:1
FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /workspace
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN --mount=type=cache,target=/root/.m2 for attempt in 1 2 3 4 5; do \
      ./mvnw -B -q dependency:go-offline && exit 0; sleep $((attempt * 20)); \
    done; exit 1
COPY src src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests \
 && java -Djarmode=tools -jar target/app.jar extract --destination app

FROM eclipse-temurin:25-jre-alpine
RUN apk upgrade --no-cache && addgroup -S app && adduser -S app -G app
USER app
WORKDIR /app
COPY --from=build /workspace/app ./
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
