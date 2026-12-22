# syntax=docker/dockerfile:1
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.m2 sh ./mvnw -B -pl order -am package -DskipTests

FROM eclipse-temurin:21-jre AS runtime
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
LABEL authors="MartinLetenay"
WORKDIR /app
COPY --from=build /workspace/order/target/order-*.jar /app/app.jar
EXPOSE 8083
CMD ["java", "-jar", "app.jar"]
