package com.datashelf.service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.datashelf.config.Db;
import com.datashelf.config.Settings;
import com.datashelf.dao.BookmarkDao;
import com.datashelf.dao.CategoryDao;
import com.datashelf.dao.DatasetColumnDao;
import com.datashelf.dao.DatasetDao;
import com.datashelf.dao.DownloadDao;
import com.datashelf.dao.TagDao;
import com.datashelf.exception.ConflictException;
import com.datashelf.exception.ForbiddenException;
import com.datashelf.exception.NotFoundException;
import com.datashelf.exception.ValidationException;
import com.datashelf.model.Dataset;
import com.datashelf.model.DatasetColumn;
import com.datashelf.model.Page;
import com.datashelf.model.User;
import com.datashelf.profiler.CsvParser;
import com.datashelf.profiler.CsvTable;
import com.datashelf.profiler.DatasetProfile;
import com.datashelf.profiler.DatasetProfiler;
import com.datashelf.util.Views;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Upload, browse, preview, compare and download datasets.
 *
 * <h2>Why the upload is one transaction</h2>
 * A dataset is spread over four tables: {@code datasets} (metadata),
 * {@code dataset_files} (the stored file record), {@code dataset_columns} (the profile) and
 * {@code dataset_tags} (the tags). If the transaction failed half way, a dataset could appear
 * in search with no profile or no file, which is exactly the broken state the profiler exists
 * to prevent. {@link Db#inTransaction} therefore wraps all four writes; on any failure the
 * database rows are rolled back and the copied file is deleted from disk, so nothing is left
 * behind.
 */
@Service
public class DatasetService {

    private static final Pattern TAG = Pattern.compile("[A-Za-z0-9 _-]{1,40}");

    private final Db db;
    private final Settings settings;
    private final DatasetDao datasetDao;
    private final DatasetColumnDao columnDao;
    private final TagDao tagDao;
    private final CategoryDao categoryDao;
    private final BookmarkDao bookmarkDao;
    private final DownloadDao downloadDao;
    private final FileStorageService fileStorage;
    private final DatasetProfiler profiler;

    public DatasetService(Db db, Settings settings, DatasetDao datasetDao,
                          DatasetColumnDao columnDao, TagDao tagDao, CategoryDao categoryDao,
                          BookmarkDao bookmarkDao, DownloadDao downloadDao,
                          FileStorageService fileStorage, DatasetProfiler profiler) {
        this.db = db;
        this.settings = settings;
        this.datasetDao = datasetDao;
        this.columnDao = columnDao;
        this.tagDao = tagDao;
        this.categoryDao = categoryDao;
        this.bookmarkDao = bookmarkDao;
        this.downloadDao = downloadDao;
        this.fileStorage = fileStorage;
        this.profiler = profiler;
    }

    // ------------------------------------------------------------------ upload

    public Map<String, Object> create(MultipartFile file, String title, String description,
                                      String categoryName, String tagsCsv, String license,
                                      String source, User owner) {
        String cleanTitle = requireTitle(title);
        String cleanDescription = optional(description, 2000, "Description");
        String cleanLicense = optional(license, 60, "License");
        String cleanSource = optional(source, 120, "Source");
        Long categoryId = resolveCategory(categoryName);
        List<String> tags = parseTags(tagsCsv);

        // 1. copy the bytes into uploads/ under a random name (validates extension + size)
        StoredFile stored = fileStorage.store(file);
        Path storedFile = settings.uploadDir().resolve(stored.storedFilename());

        try {
            // 2. parse + validate the CSV and build the whole profile in memory
            CsvTable table = CsvParser.parse(storedFile);
            DatasetProfile profile = profiler.profile(table);

            // 3. one transaction for metadata + file record + column profiles + tags
            //    (setAutoCommit(false) ... commit / rollback, see Db.inTransaction)
            String status = "ADMIN".equals(owner.role()) ? "APPROVED" : "PENDING";
            long id = db.inTransaction(connection -> {
                long datasetId = datasetDao.insert(connection, new DatasetDao.DatasetInsert(
                        owner.id(), categoryId, cleanTitle, cleanDescription, cleanLicense,
                        cleanSource, profile.rowCount(), profile.columnCount(), status,
                        profile.qualityScore(), profile.qualityExplanation()));
                datasetDao.insertFile(connection, datasetId, stored.originalFilename(),
                        stored.storedFilename(), stored.relativePath(), stored.sizeBytes(),
                        stored.checksumSha256());
                columnDao.insertBatch(connection, datasetId, profile.columns());
                for (String tag : tags) {
                    tagDao.link(connection, datasetId, tagDao.findOrCreate(connection, tag));
                }
                return datasetId;
            });
            return detail(id, owner);
        } catch (IOException e) {
            fileStorage.deleteQuietly(storedFile);
            throw new ValidationException("The uploaded file could not be read. Please try again.");
        } catch (RuntimeException e) {
            // The CSV was rejected or the transaction rolled back: do not keep the file.
            fileStorage.deleteQuietly(storedFile);
            throw e;
        }
    }

    // ------------------------------------------------------------------- reads

    public Page<Dataset> list(DatasetDao.DatasetQuery query, int page, int size) {
        int pageSize = clampSize(size);
        int pageNumber = Math.max(1, page);
        return db.read(connection -> {
            long total = datasetDao.count(connection, query);
            List<Dataset> content = datasetDao.findPage(connection, query, pageSize,
                    (pageNumber - 1) * pageSize);
            return new Page<>(content, pageNumber, pageSize, total);
        });
    }

    public Map<String, Object> detail(long id, User viewer) {
        Dataset dataset = visible(id, viewer);
        return detailOf(dataset, viewer);
    }

    public Map<String, Object> profile(long id, User viewer) {
        Dataset dataset = visible(id, viewer);
        List<DatasetColumn> columns = db.read(connection -> columnDao.findByDataset(connection, id));
        List<Map<String, Object>> columnJson = new ArrayList<>(columns.size());
        for (DatasetColumn column : columns) {
            columnJson.add(Views.column(column));
        }
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("dataset", Views.datasetSummary(dataset));
        json.put("qualityScore", dataset.qualityScore());
        json.put("qualityExplanation", dataset.qualityExplanation());
        json.put("rowCount", dataset.rowCount());
        json.put("columnCount", dataset.columnCount());
        json.put("columns", columnJson);
        return json;
    }

    /** First N rows as JSON, so the browser can draw a table without downloading the file. */
    public Map<String, Object> preview(long id, Integer rows, User viewer) {
        Dataset dataset = visible(id, viewer);
        int requested = rows == null || rows < 1 ? 50 : rows;
        requested = Math.min(requested, settings.previewMaxRows());
        Path path = fileStorage.resolve(dataset.filePath());
        try {
            CsvTable table = CsvParser.parse(path);
            int shown = Math.min(requested, table.rowCount());
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("datasetId", dataset.id());
            json.put("columns", table.headers());
            json.put("rows", table.rows().subList(0, shown));
            json.put("shownRows", shown);
            json.put("totalRows", table.rowCount());
            return json;
        } catch (IOException e) {
            throw new ValidationException("The stored CSV file could not be read.");
        }
    }

    /**
     * Logs the download and increments the counter in one transaction, then returns the file
     * path. The transaction makes sure a logged download and the dataset counter never drift.
     */
    public DownloadTicket prepareDownload(long id, User viewer, Long apiKeyId, String clientIp) {
        return db.inTransaction(connection -> {
            Dataset dataset = datasetDao.requireById(connection, id);
            if (!"APPROVED".equals(dataset.status()) && !canManage(dataset, viewer)) {
                throw new NotFoundException("Dataset " + id + " was not found.");
            }
            downloadDao.insert(connection, id, viewer == null ? null : viewer.id(), apiKeyId,
                    clientIp);
            datasetDao.incrementDownloads(connection, id);
            return new DownloadTicket(dataset, fileStorage.resolve(dataset.filePath()));
        });
    }

    // ------------------------------------------------------------------ compare

    public Map<String, Object> compare(long a, long b) {
        Dataset first = visible(a, null);
        Dataset second = visible(b, null);
        List<DatasetColumn> columnsA = db.read(connection -> columnDao.findByDataset(connection, a));
        List<DatasetColumn> columnsB = db.read(connection -> columnDao.findByDataset(connection, b));

        Map<String, String> typesA = new LinkedHashMap<>();
        for (DatasetColumn column : columnsA) {
            typesA.putIfAbsent(column.name(), column.detectedType());
        }
        Map<String, String> typesB = new LinkedHashMap<>();
        for (DatasetColumn column : columnsB) {
            typesB.putIfAbsent(column.name(), column.detectedType());
        }

        List<Map<String, Object>> matching = new ArrayList<>();
        List<Map<String, Object>> mismatches = new ArrayList<>();
        List<Map<String, Object>> onlyInA = new ArrayList<>();
        List<Map<String, Object>> onlyInB = new ArrayList<>();

        for (Map.Entry<String, String> entry : typesA.entrySet()) {
            String typeB = typesB.get(entry.getKey());
            Map<String, Object> column = new LinkedHashMap<>();
            column.put("name", entry.getKey());
            if (typeB == null) {
                column.put("type", entry.getValue());
                onlyInA.add(column);
            } else if (typeB.equals(entry.getValue())) {
                column.put("type", entry.getValue());
                matching.add(column);
            } else {
                column.put("a", entry.getValue());
                column.put("b", typeB);
                mismatches.add(column);
            }
        }
        for (Map.Entry<String, String> entry : typesB.entrySet()) {
            if (!typesA.containsKey(entry.getKey())) {
                Map<String, Object> column = new LinkedHashMap<>();
                column.put("name", entry.getKey());
                column.put("type", entry.getValue());
                onlyInB.add(column);
            }
        }

        int union = typesA.size() + onlyInB.size();
        double similarity = union == 0 ? 0.0 : (double) matching.size() / union;

        Map<String, Object> json = new LinkedHashMap<>();
        json.put("a", datasetRef(first));
        json.put("b", datasetRef(second));
        json.put("matchingColumns", matching);
        json.put("typeMismatches", mismatches);
        json.put("onlyInA", onlyInA);
        json.put("onlyInB", onlyInB);
        json.put("schemaSimilarity", Views.round(similarity * 100, 1));
        return json;
    }

    // ------------------------------------------------------------------ updates

    public Map<String, Object> update(long id, String title, String description,
                                      String categoryName, String tagsCsv, String license,
                                      String source, User actor) {
        Dataset existing = db.read(connection -> datasetDao.requireById(connection, id));
        if (!canManage(existing, actor)) {
            throw new ForbiddenException("Only the owner or an admin can edit this dataset.");
        }
        String cleanTitle = requireTitle(title == null ? existing.title() : title);
        String cleanDescription = description == null ? existing.description()
                : optional(description, 2000, "Description");
        String cleanLicense = license == null ? existing.license()
                : optional(license, 60, "License");
        String cleanSource = source == null ? existing.source()
                : optional(source, 120, "Source");
        Long categoryId = categoryName == null ? existing.categoryId() : resolveCategory(categoryName);
        List<String> tags = tagsCsv == null ? null : parseTags(tagsCsv);

        db.inTransaction(connection -> {
            datasetDao.updateMetadata(connection, id, cleanTitle, cleanDescription, categoryId,
                    cleanLicense, cleanSource);
            if (tags != null) {
                tagDao.unlinkAll(connection, id);
                for (String tag : tags) {
                    tagDao.link(connection, id, tagDao.findOrCreate(connection, tag));
                }
            }
            return null;
        });
        return detail(id, actor);
    }

    public void delete(long id, User actor) {
        Dataset dataset = db.read(connection -> datasetDao.requireById(connection, id));
        if (!canManage(dataset, actor)) {
            throw new ForbiddenException("Only the owner or an admin can delete this dataset.");
        }
        db.inTransaction(connection -> {
            datasetDao.delete(connection, id);
            return null;
        });
        if (dataset.filePath() != null && dataset.filePath().startsWith("uploads/")) {
            fileStorage.deleteQuietly(fileStorage.resolve(dataset.filePath()));
        }
    }

    // -------------------------------------------------------------------- admin

    public Page<Dataset> moderation(int page, int size) {
        DatasetDao.DatasetQuery query = new DatasetDao.DatasetQuery(null, null, null, null,
                null, null, null, null, "oldest", "PENDING", null);
        return list(query, page, size);
    }

    public Map<String, Object> approve(long id, User admin) {
        Dataset dataset = db.read(connection -> datasetDao.requireById(connection, id));
        if ("APPROVED".equals(dataset.status())) {
            throw new ConflictException("Dataset " + id + " is already approved.");
        }
        db.inTransaction(connection -> {
            datasetDao.updateStatus(connection, id, "APPROVED", null);
            return null;
        });
        return detail(id, admin);
    }

    public Map<String, Object> reject(long id, String reason, User admin) {
        Dataset dataset = db.read(connection -> datasetDao.requireById(connection, id));
        if ("REJECTED".equals(dataset.status())) {
            throw new ConflictException("Dataset " + id + " is already rejected.");
        }
        String cleanReason = requireTitle(reason);
        db.inTransaction(connection -> {
            datasetDao.updateStatus(connection, id, "REJECTED", cleanReason);
            return null;
        });
        return detail(id, admin);
    }

    // -------------------------------------------------------------------- owner

    public Page<Dataset> byOwner(long ownerId, int page, int size) {
        DatasetDao.DatasetQuery query = new DatasetDao.DatasetQuery(null, null, null, null,
                null, null, null, null, "newest", null, ownerId);
        return list(query, page, size);
    }

    public List<Map<String, Object>> downloadsOverTime(long ownerId) {
        return db.read(connection -> downloadDao.weeklyForOwner(connection, ownerId, 8));
    }

    public Map<String, Object> ownerStats(long ownerId) {
        return db.read(connection -> datasetDao.ownerStats(connection, ownerId));
    }

    public Page<com.datashelf.model.Download> downloadsByUser(User user, int page, int size) {
        int pageSize = clampSize(size);
        int pageNumber = Math.max(1, page);
        return db.read(connection -> {
            long total = downloadDao.countByUser(connection, user.id());
            List<com.datashelf.model.Download> content = downloadDao.findByUser(connection,
                    user.id(), pageSize, (pageNumber - 1) * pageSize);
            return new Page<>(content, pageNumber, pageSize, total);
        });
    }

    public List<Dataset> bookmarked(long userId) {
        return db.read(connection -> datasetDao.findBookmarked(connection, userId));
    }

    public List<String> suggestTitles(String query) {
        String clean = query == null ? "" : query.trim();
        if (clean.isEmpty()) {
            return List.of();
        }
        return db.read(connection -> datasetDao.suggestTitles(connection, clean, 8));
    }

    // ------------------------------------------------------------------ helpers

    /** The dataset if it is public, or if the viewer owns it / is an admin. */
    private Dataset visible(long id, User viewer) {
        Dataset dataset = db.read(connection -> datasetDao.requireById(connection, id));
        if (!"APPROVED".equals(dataset.status()) && !canManage(dataset, viewer)) {
            throw new NotFoundException("Dataset " + id + " was not found.");
        }
        return dataset;
    }

    private boolean canManage(Dataset dataset, User viewer) {
        return viewer != null
                && (viewer.id() == dataset.ownerId() || "ADMIN".equals(viewer.role()));
    }

    private Map<String, Object> detailOf(Dataset dataset, User viewer) {
        List<String> tags = db.read(connection -> tagDao.findNamesByDataset(connection, dataset.id()));
        boolean bookmarked = viewer != null
                && db.read(connection -> bookmarkDao.exists(connection, viewer.id(), dataset.id()));
        boolean owned = viewer != null && viewer.id() == dataset.ownerId();
        return Views.datasetDetail(dataset, tags, bookmarked, owned);
    }

    private Map<String, Object> datasetRef(Dataset dataset) {
        Map<String, Object> ref = new LinkedHashMap<>();
        ref.put("id", dataset.id());
        ref.put("title", dataset.title());
        ref.put("rowCount", dataset.rowCount());
        ref.put("columnCount", dataset.columnCount());
        return ref;
    }

    private String requireTitle(String title) {
        String clean = title == null ? "" : title.trim();
        if (clean.length() < 3) {
            throw new ValidationException("Title must be at least 3 characters long.");
        }
        if (clean.length() > 150) {
            throw new ValidationException("Title must be at most 150 characters long.");
        }
        return clean;
    }

    private String optional(String value, int max, String field) {
        String clean = value == null ? "" : value.trim();
        if (clean.length() > max) {
            throw new ValidationException(field + " must be at most " + max + " characters long.");
        }
        return clean.isEmpty() ? null : clean;
    }

    private Long resolveCategory(String categoryName) {
        if (categoryName == null || categoryName.isBlank()) {
            return null;
        }
        String name = categoryName.trim();
        return db.read(connection -> categoryDao.findByName(connection, name))
                .map(category -> category.id())
                .orElseThrow(() -> new ValidationException(
                        "Unknown category '" + name + "'. Choose one from GET /api/categories."));
    }

    private List<String> parseTags(String tagsCsv) {
        if (tagsCsv == null || tagsCsv.isBlank()) {
            return List.of();
        }
        List<String> tags = new ArrayList<>();
        Set<String> seen = new java.util.LinkedHashSet<>();
        for (String part : tagsCsv.split(",")) {
            String tag = part.trim();
            if (tag.isEmpty()) {
                continue;
            }
            if (!TAG.matcher(tag).matches()) {
                throw new ValidationException("Tag '" + tag
                        + "' is invalid: use 1-40 letters, digits, spaces, '_' or '-'.");
            }
            if (seen.add(tag.toLowerCase())) {
                tags.add(tag);
            }
        }
        if (tags.size() > 8) {
            throw new ValidationException("A dataset can have at most 8 tags.");
        }
        return tags;
    }

    private int clampSize(int size) {
        if (size <= 0) {
            return settings.pageSizeDefault();
        }
        return Math.min(size, settings.pageSizeMax());
    }
}
