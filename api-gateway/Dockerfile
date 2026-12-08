FROM eclipse-temurin:21-jdk
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
LABEL authors="MartinLetenay"
WORKDIR /app
COPY ./target/api-gateway-*.jar /app/app.jar
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]
