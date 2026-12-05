FROM eclipse-temurin:21-jdk
LABEL authors="MartinLetenay"
WORKDIR /app
COPY ./target/product-*.jar /app/app.jar
EXPOSE 8081
CMD ["java", "-jar", "app.jar"]
