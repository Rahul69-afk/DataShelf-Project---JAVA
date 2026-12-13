# DataShelf - multi-stage image.
# Stage 1 builds the jar from source, so no jar needs to be committed.
# Stage 2 runs the jar on a small Java 17 runtime.

# ---------- stage 1: build ----------
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /build

# Dependencies first: this layer is cached until pom.xml changes.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

# Then the sources. schema.sql and sample-data.sql are in src/main/resources,
# so they end up inside the jar.
COPY src ./src
RUN mvn -B -DskipTests package

# ---------- stage 2: run ----------
FROM eclipse-temurin:17-jre

WORKDIR /app

# Only the runnable jar from stage 1.
COPY --from=build /build/target/datashelf-1.0.0.jar app.jar

# The sample CSVs are read at first start to seed the demo catalogue.
COPY sample-datasets ./sample-datasets

# Uploaded and seeded CSV files. Mount a volume here on a cloud host.
ENV DATASHELF_UPLOAD_DIR=/app/uploads
RUN mkdir -p /app/uploads

# The host gives PORT (Render and most others). Do not set PORT here:
# a fixed value would hide the host's port and the app would listen on the wrong one.
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
