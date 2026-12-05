FROM eclipse-temurin:21-jdk
LABEL authors="MartinLetenay"
WORKDIR /app
COPY ./target/auth-*.jar /app/app.jar
EXPOSE 8082
CMD ["java", "-jar", "app.jar"]
