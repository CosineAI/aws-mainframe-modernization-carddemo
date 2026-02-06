# Multi-stage build for CardDemo Java modernization

FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
RUN mvn -q -f java/pom.xml -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
# Copy compiled fat jar (shade produces main jar and keeps original-*)
COPY --from=build /workspace/java/app/target/carddemo-app-1.0.0-SNAPSHOT.jar /app/app.jar
# Copy run helper
COPY --from=build /workspace/java/app/src/main/resources/run.sh /app/run.sh
RUN chmod +x /app/run.sh
# Default input/output
ENV INPUT_DIR=/workspace/app/data/ASCII
ENV OUTPUT_DIR=/workspace/java/out
# Runtime mount points for data in/out (optional)
VOLUME ["/workspace"]
ENTRYPOINT ["/app/run.sh"]
