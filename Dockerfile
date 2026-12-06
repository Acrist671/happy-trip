# Match the Gradle version in gradle/wrapper/gradle-wrapper.properties.
FROM gradle:9.8.2-jdk21 AS build
WORKDIR /app

COPY gradle/ gradle/
COPY build.gradle settings.gradle ./

COPY src/ src/
RUN gradle bootJar --no-daemon

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/build/libs/happy-trip-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]