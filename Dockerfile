FROM gradle:8.7-jdk21 AS build
WORKDIR /app
COPY . .

RUN chmod +x gradlew

RUN ./gradlew bootJar -x test

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

COPY --from=build /app/build/libs/*.jar app.jar

ENTRYPOINT ["java", "-Xmx350m", "-jar", "app.jar"]