package com.datashelf.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.datashelf.dao.UserDao;
import com.datashelf.service.SampleDataLoader;

/**
 * Runs on startup, before the first request is served:
 *
 * <ol>
 *   <li>{@code schema.sql} is applied (every statement is CREATE TABLE IF NOT EXISTS, so
 *       restarting the app is harmless);</li>
 *   <li>if no users exist yet, the sample data is loaded: 5 accounts, 24 datasets, reviews,
 *       bookmarks and eight weeks of downloads.</li>
 * </ol>
 *
 * Run {@code schema.sql} manually once as well, if you prefer to create the database by hand.
 */
@Component
public class DatabaseInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseInitializer.class);

    private final Db db;
    private final UserDao userDao;
    private final SampleDataLoader sampleDataLoader;

    public DatabaseInitializer(Db db, UserDao userDao, SampleDataLoader sampleDataLoader) {
        this.db = db;
        this.userDao = userDao;
        this.sampleDataLoader = sampleDataLoader;
    }

    @Override
    public void run(ApplicationArguments args) {
        SqlScripts.run(db, "schema.sql");
        log.info("Schema applied.");

        long users = db.read(userDao::count);
        if (users == 0) {
            log.info("Empty database: loading sample data (this profiles 24 datasets)...");
            sampleDataLoader.load();
        } else {
            log.info("Database already has {} users; skipping sample data.", users);
        }

        // A free host can delete the upload folder between restarts. Put the demo files back.
        sampleDataLoader.repairMissingFiles();
    }
}
