package com.datashelf;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * DataShelf - a dataset marketplace with automatic CSV profiling.
 *
 * The application is a plain Spring Boot web app: @RestController classes expose JSON,
 * services hold business rules, DAO classes talk to MySQL with plain JDBC.
 */
@SpringBootApplication
public class DataShelfApplication {

    public static void main(String[] args) {
        SpringApplication.run(DataShelfApplication.class, args);
    }
}
