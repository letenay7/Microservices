FROM eclipse-temurin:21-jdk
LABEL authors="MartinLetenay"
WORKDIR /app
COPY ./target/api-gateway-*.jar /app/app.jar
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]
