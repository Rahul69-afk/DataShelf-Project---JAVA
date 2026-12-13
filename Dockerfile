# DataShelf - simple single-stage image.
# Build the jar first:  mvn clean package
# Then build the image: docker build -t datashelf .
FROM eclipse-temurin:17-jre

WORKDIR /app

# The runnable jar (built by spring-boot-maven-plugin repackage).
COPY target/datashelf-1.0.0.jar app.jar

# The sample CSVs are read at first start to seed the demo catalogue.
COPY sample-datasets ./sample-datasets

# Uploaded and seeded CSV files. Mount a volume here on a cloud host.
ENV DATASHELF_UPLOAD_DIR=/app/uploads
RUN mkdir -p /app/uploads

ENV PORT=8080
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
