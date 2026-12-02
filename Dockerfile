FROM eclipse-temurin:17-jre
WORKDIR /app
# Jar is built by `./gradlew build` before this; the pattern skips the *-plain.jar
COPY build/libs/*-SNAPSHOT.jar app.jar
# Run as an unprivileged user so a compromised app can't act as root in the container
RUN useradd --system --uid 10001 app
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
