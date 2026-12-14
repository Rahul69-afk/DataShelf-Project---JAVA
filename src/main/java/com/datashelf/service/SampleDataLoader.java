package com.datashelf.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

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
 * Seeds the demo content on first start and keeps the demo files on disk afterwards.
 *
 * <p>{@code sample-data.sql} inserts the accounts, categories, tags, the 24 datasets (with
 * their {@code dataset_files} rows pointing at {@code sample-datasets/*.csv}), the
 * {@code dataset_tags} links, reviews, bookmarks and eight weeks of download history.</p>
 *
 * <p>The column profiles are NOT hard-coded: for every seeded dataset this loader copies the
 * sample CSV into the upload folder under the sample's own file name (for example
 * {@code uploads/city_temperatures.csv}), computes the SHA-256, runs the real profiling engine
 * and stores the result with a batch insert. Stable names mean a restart can put the file back
 * without guessing.</p>
 *
 * <p>{@link #repairMissingFiles()} runs on every start. A free host can wipe the disk between
 * restarts, but the database rows stay. The repair finds every row whose stored file is gone
 * and copies the matching sample CSV back: by file name first, then by the SHA-256 checksum
 * already stored on the row. User-uploaded files have no matching sample, so they are left
 * alone with a warning in the log.</p>
 */
@Component
public class SampleDataLoader {

    private static final Logger log = LoggerFactory.getLogger(SampleDataLoader.class);

    /** Folder with the demo CSVs, relative to the working folder (or the jar in Docker). */
    private static final Path SAMPLE_DIR = Path.of("sample-datasets");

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
        Set<Long> profiledDatasets = db.read(this::readProfiledDatasetIds);
        int profiled = 0;
        int skipped = 0;
        for (SeededFile file : seeded) {
            if (profileAndStore(file, profiledDatasets)) {
                profiled++;
            } else {
                skipped++;
            }
        }

        // Ratings and download counters are derived from the seeded review/download rows.
        db.inTransaction(connection -> {
            datasetDao.recomputeAllRatings(connection);
            datasetDao.recomputeAllDownloadCounts(connection);
            return null;
        });
        log.info("Sample data ready: {} datasets profiled, {} already complete (of {}).",
                profiled, skipped, seeded.size());
    }

    /**
     * Copies back every demo file that the database expects but the disk lost. Runs on each
     * start and changes nothing when the files are already there.
     */
    public void repairMissingFiles() {
        List<StoredFileRow> rows = db.read(this::readStoredFiles);
        if (rows.isEmpty()) {
            return;
        }
        Map<String, Path> samplesByChecksum = indexSampleFiles();
        Map<String, Path> samplesByName = indexSampleFilesByName();

        int present = 0;
        int restored = 0;
        int notFound = 0;
        Path uploadDir = settings.uploadDir();
        for (StoredFileRow row : rows) {
            String storedFilename = row.storedFilename();
            if (storedFilename == null || storedFilename.isBlank()) {
                log.warn("Dataset {} has no stored file name; leaving it alone.", row.datasetId());
                notFound++;
                continue;
            }
            Path target = uploadDir.resolve(Path.of(storedFilename).getFileName().toString());
            if (Files.isReadable(target)) {
                present++;
                continue;
            }

            Path sample = row.checksum() == null ? null : samplesByChecksum.get(row.checksum());
            if (sample == null) {
                // Older rows can hold a random name; match it to the stable sample name.
                sample = samplesByName.get(target.getFileName().toString());
            }
            if (sample == null) {
                log.warn("Stored file is gone and no sample CSV matches dataset {} ({}); "
                        + "leaving it alone. This happens for user uploads on a host with "
                        + "a temporary disk.", row.datasetId(), storedFilename);
                notFound++;
                continue;
            }
            try {
                Files.createDirectories(uploadDir);
                Files.copy(sample, target, StandardCopyOption.REPLACE_EXISTING);
                restored++;
            } catch (IOException e) {
                log.warn("Could not restore {} from {}: {}", target, sample, e.getMessage());
                notFound++;
            }
        }
        log.info("Demo file check: {} present, {} restored, {} still missing.",
                present, restored, notFound);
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

    private List<StoredFileRow> readStoredFiles(java.sql.Connection connection)
            throws java.sql.SQLException {
        String sql = """
                SELECT dataset_id, stored_filename, checksum_sha256
                FROM dataset_files
                ORDER BY dataset_id
                """;
        List<StoredFileRow> rows = new ArrayList<>();
        try (java.sql.PreparedStatement statement = connection.prepareStatement(sql);
             java.sql.ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                rows.add(new StoredFileRow(rs.getLong("dataset_id"),
                        rs.getString("stored_filename"), rs.getString("checksum_sha256")));
            }
        }
        return rows;
    }

    private Set<Long> readProfiledDatasetIds(java.sql.Connection connection)
            throws java.sql.SQLException {
        Set<Long> ids = new HashSet<>();
        try (java.sql.PreparedStatement statement =
                     connection.prepareStatement("SELECT DISTINCT dataset_id FROM dataset_columns");
             java.sql.ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                ids.add(rs.getLong("dataset_id"));
            }
        }
        return ids;
    }

    /** SHA-256 -> sample file, computed once per start (six small files). */
    private Map<String, Path> indexSampleFiles() {
        Map<String, Path> byChecksum = new HashMap<>();
        for (Path file : sampleFiles()) {
            try {
                byChecksum.putIfAbsent(Hashing.sha256Hex(file), file);
            } catch (IOException e) {
                log.warn("Could not read sample CSV {}: {}", file, e.getMessage());
            }
        }
        return byChecksum;
    }

    /** Stable file name -> sample file, the fast path for the repair step. */
    private Map<String, Path> indexSampleFilesByName() {
        Map<String, Path> byName = new HashMap<>();
        for (Path file : sampleFiles()) {
            byName.putIfAbsent(file.getFileName().toString(), file);
        }
        return byName;
    }

    private List<Path> sampleFiles() {
        if (!Files.isDirectory(SAMPLE_DIR)) {
            log.warn("Sample folder not found: {}", SAMPLE_DIR.toAbsolutePath());
            return List.of();
        }
        try (Stream<Path> stream = Files.list(SAMPLE_DIR)) {
            return stream
                    .filter(path -> path.getFileName().toString()
                            .toLowerCase(Locale.ROOT).endsWith(".csv"))
                    .toList();
        } catch (IOException e) {
            log.warn("Could not list {}: {}", SAMPLE_DIR.toAbsolutePath(), e.getMessage());
            return List.of();
        }
    }

    private boolean profileAndStore(SeededFile seeded, Set<Long> profiledDatasets) {
        Path sample = Path.of(seeded.samplePath());
        if (!Files.isReadable(sample)) {
            log.warn("Sample CSV not found, skipping dataset {}: {}", seeded.datasetId(), sample);
            return false;
        }
        String storedFilename = sample.getFileName().toString();
        Path target = settings.uploadDir().resolve(storedFilename);

        // Already copied and already profiled: nothing to do, so a restart is cheap.
        if (Files.isReadable(target) && profiledDatasets.contains(seeded.datasetId())) {
            return false;
        }

        try {
            Files.createDirectories(settings.uploadDir());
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

    private record StoredFileRow(long datasetId, String storedFilename, String checksum) {
    }
}
