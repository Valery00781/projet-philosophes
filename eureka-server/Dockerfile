# Image de base : Java 21 (JRE suffit pour exécuter)
FROM eclipse-temurin:21-jre
WORKDIR /app
# Le jar est construit AVANT par "mvn clean package"
COPY target/eureka-server-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8761
ENTRYPOINT ["java", "-jar", "app.jar"]