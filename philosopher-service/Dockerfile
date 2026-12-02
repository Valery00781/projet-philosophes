FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/philosopher-service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8100
ENTRYPOINT ["java", "-jar", "app.jar"]