FROM eclipse-temurin:17-jre
WORKDIR /app
# Jar is built by `./gradlew build` before this; the pattern skips the *-plain.jar
COPY build/libs/*-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
