# Build: compiles the project with Maven (no Maven needed on the server).
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q package -DskipTests

# Run: only the Java runtime and the built application.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
# The free server has 512 MB of memory; times are shown in Romanian time, not the server's UTC.
ENV TZ=Europe/Bucharest
ENV JAVA_TOOL_OPTIONS="-Xmx300m -XX:+UseSerialGC -Duser.timezone=Europe/Bucharest"
ENV SPRING_PROFILES_ACTIVE=cloud
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
