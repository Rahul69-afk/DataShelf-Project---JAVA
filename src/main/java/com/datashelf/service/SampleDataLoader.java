package com.datashelf.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import com.datashelf.config.Db;
import com.datashelf.config.Settings;
import com.datashelf.config.SqlScripts;
import com.datashelf.dao.DatasetColumnDao;
import com.datashelf.dao.DatasetDao;
import com.datashelf.profiler.DatasetProfile;
import com.datashelf.profiler.DatasetProfiler;
import com.datashelf.util.Hashing;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Seeds the demo content on first start.
 *
 * <p>{@code sample-data.sql} inserts the accounts, categories, tags, the 24 datasets (with
 * their {@code dataset_files} rows pointing at {@code sample-datasets/*.csv}), the
 * {@code dataset_tags} links, reviews, bookmarks and eight weeks of download history.</p>
 *
 * <p>The column profiles are NOT hard-coded: for every seeded dataset this loader copies the
 * sample CSV into {@code uploads/} under a random name, computes the SHA-256, runs the real
 * profiling engine and stores the result with a batch insert. That way the numbers on the site
 * are produced by the same code that profiles real uploads, and the seeded quality scores are
 * consistent with the file contents.</p>
 */
@Component
public class SampleDataLoader {

    private static final Logger log = LoggerFactory.getLogger(SampleDataLoader.class);

    private final Db db;
    private final Settings settings;
    private final DatasetDao datasetDao;
    private final DatasetColumnDao columnDao;
    private final DatasetProfiler profiler;

    public SampleDataLoader(Db db, Settings settings, DatasetDao datasetDao,
                           DatasetColumnDao columnDao, DatasetProfiler profiler) {
        this.db = db;
        this.settings = settings;
        this.datasetDao = datasetDao;
        this.columnDao = columnDao;
        this.profiler = profiler;
    }

    public void load() {
        SqlScripts.run(db, "sample-data.sql");

        List<SeededFile> seeded = db.read(this::readSeededFiles);
        int profiled = 0;
        for (SeededFile file : seeded) {
            if (profileAndStore(file)) {
                profiled++;
            }
        }

        // Ratings and download counters are derived from the seeded review/download rows.
        db.inTransaction(connection -> {
            datasetDao.recomputeAllRatings(connection);
            datasetDao.recomputeAllDownloadCounts(connection);
            return null;
        });
        log.info("Sample data loaded: {} datasets profiled out of {}.", profiled, seeded.size());
    }

    private List<SeededFile> readSeededFiles(java.sql.Connection connection) throws java.sql.SQLException {
        String sql = """
                SELECT f.dataset_id, f.file_path
                FROM dataset_files f
                WHERE f.file_path LIKE 'sample-datasets/%'
                ORDER BY f.dataset_id
                """;
        List<SeededFile> files = new ArrayList<>();
        try (java.sql.PreparedStatement statement = connection.prepareStatement(sql);
             java.sql.ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                files.add(new SeededFile(rs.getLong("dataset_id"), rs.getString("file_path")));
            }
        }
        return files;
    }

    private boolean profileAndStore(SeededFile seeded) {
        Path sample = Path.of(seeded.samplePath());
        if (!Files.isReadable(sample)) {
            log.warn("Sample CSV not found, skipping dataset {}: {}", seeded.datasetId(), sample);
            return false;
        }
        String storedFilename = Hashing.randomHex(16) + ".csv";
        Path target = settings.uploadDir().resolve(storedFilename);
        try {
            Files.copy(sample, target, StandardCopyOption.REPLACE_EXISTING);
            long size = Files.size(target);
            String checksum = Hashing.sha256Hex(target);
            DatasetProfile profile = profiler.profile(target);

            db.inTransaction(connection -> {
                datasetDao.updateFile(connection, seeded.datasetId(), storedFilename,
                        "uploads/" + storedFilename, size, checksum);
                datasetDao.updateProfileSummary(connection, seeded.datasetId(),
                        profile.rowCount(), profile.columnCount(), profile.qualityScore(),
                        profile.qualityExplanation());
                columnDao.deleteByDataset(connection, seeded.datasetId());
                columnDao.insertBatch(connection, seeded.datasetId(), profile.columns());
                return null;
            });
            return true;
        } catch (IOException e) {
            log.warn("Could not profile sample CSV {}: {}", sample, e.getMessage());
            return false;
        }
    }

    private record SeededFile(long datasetId, String samplePath) {
    }
}
