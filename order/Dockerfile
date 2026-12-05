FROM eclipse-temurin:21-jdk
LABEL authors="MartinLetenay"
WORKDIR /app
COPY ./target/order-*.jar /app/app.jar
EXPOSE 8083
CMD ["java", "-jar", "app.jar"]
