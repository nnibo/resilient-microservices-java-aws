# Stage 1: build the jar with Maven (tests are skipped because contextLoads needs a database and AWS access)
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Download dependencies first, so this layer is cached while only the source code changes
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q package -DskipTests

# Stage 2: only the JRE and the jar go into the final image
FROM eclipse-temurin:21-jre
WORKDIR /app

# Run as a non-root user
RUN groupadd --system app && useradd --system --gid app app
USER app

COPY --from=build /app/target/payments-*.jar app.jar

EXPOSE 8081

# Let the JVM size its heap from the container memory limit
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0"

ENTRYPOINT ["java", "-jar", "app.jar"]
