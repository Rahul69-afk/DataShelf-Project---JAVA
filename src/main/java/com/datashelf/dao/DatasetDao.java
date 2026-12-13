package com.datashelf.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import com.datashelf.exception.NotFoundException;
import com.datashelf.model.Dataset;
import org.springframework.stereotype.Repository;

/**
 * JDBC access to datasets joined with dataset_files, users and categories.
 *
 * <p>The search filter is built once in {@link #where(DatasetQuery, List)} and reused by the
 * page query and the COUNT query, so the total always matches the rows returned.</p>
 */
@Repository
public class DatasetDao {

    /** Columns every dataset query selects (kept in one place to avoid drift). */
    private static final String SELECT_COLUMNS = """
            SELECT d.id, d.owner_id, u.username AS owner_username, d.category_id, c.name AS category_name,
                   d.title, d.description, d.license, d.source,
                   f.original_filename, f.stored_filename, f.file_path, f.file_size, f.checksum_sha256,
                   d.row_count, d.column_count, d.status, d.rejection_reason,
                   d.quality_score, d.quality_explanation, d.download_count,
                   d.rating_avg, d.rating_count, d.created_at, d.updated_at
            FROM datasets d
            JOIN users u ON u.id = d.owner_id
            LEFT JOIN categories c ON c.id = d.category_id
            JOIN dataset_files f ON f.dataset_id = d.id
            """;

    /** Insert of the dataset metadata row. */
    public long insert(Connection connection, DatasetInsert insert) throws SQLException {
        String sql = """
                INSERT INTO datasets
                    (owner_id, category_id, title, description, license, source, row_count, column_count,
                     status, quality_score, quality_explanation)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, insert.ownerId());
            if (insert.categoryId() == null) {
                statement.setNull(2, java.sql.Types.BIGINT);
            } else {
                statement.setLong(2, insert.categoryId());
            }
            statement.setString(3, insert.title());
            statement.setString(4, insert.description());
            statement.setString(5, insert.license());
            statement.setString(6, insert.source());
            statement.setInt(7, insert.rowCount());
            statement.setInt(8, insert.columnCount());
            statement.setString(9, insert.status());
            statement.setInt(10, insert.qualityScore());
            statement.setString(11, insert.qualityExplanation());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    /** Insert of the stored-file record (part of the same upload transaction). */
    public void insertFile(Connection connection, long datasetId, String originalFilename,
                           String storedFilename, String filePath, long fileSize,
                           String checksumSha256) throws SQLException {
        String sql = """
                INSERT INTO dataset_files
                    (dataset_id, original_filename, stored_filename, file_path, file_size, checksum_sha256)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, datasetId);
            statement.setString(2, originalFilename);
            statement.setString(3, storedFilename);
            statement.setString(4, filePath);
            statement.setLong(5, fileSize);
            statement.setString(6, checksumSha256);
            statement.executeUpdate();
        }
    }

    public java.util.Optional<Dataset> findById(Connection connection, long id) throws SQLException {
        String sql = SELECT_COLUMNS + " WHERE d.id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? java.util.Optional.of(map(rs)) : java.util.Optional.empty();
            }
        }
    }

    public Dataset requireById(Connection connection, long id) throws SQLException {
        return findById(connection, id)
                .orElseThrow(() -> new NotFoundException("Dataset " + id + " was not found."));
    }

    /** A page of datasets that match the query, ordered by the requested sort. */
    public List<Dataset> findPage(Connection connection, DatasetQuery query, int limit, int offset)
            throws SQLException {
        List<Object> parameters = new ArrayList<>();
        String where = where(query, parameters);
        String sql = SELECT_COLUMNS + where + " ORDER BY " + orderBy(query.sort())
                + " LIMIT ? OFFSET ?";
        List<Dataset> datasets = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            for (Object parameter : parameters) {
                bind(statement, index++, parameter);
            }
            statement.setInt(index++, limit);
            statement.setInt(index, offset);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    datasets.add(map(rs));
                }
            }
        }
        return datasets;
    }

    public long count(Connection connection, DatasetQuery query) throws SQLException {
        List<Object> parameters = new ArrayList<>();
        String where = where(query, parameters);
        String sql = "SELECT COUNT(*) FROM datasets d "
                + "JOIN dataset_files f ON f.dataset_id = d.id " + where;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            for (Object parameter : parameters) {
                bind(statement, index++, parameter);
            }
            try (ResultSet rs = statement.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    /**
     * The shared WHERE clause. It always starts with "1 = 1" so every condition can simply be
     * appended with "AND". Every value is a "?" parameter - never string concatenation - which
     * is what protects the queries from SQL injection.
     */
    private String where(DatasetQuery query, List<Object> parameters) {
        StringBuilder sql = new StringBuilder(" WHERE 1 = 1");

        if (query.status() != null) {
            sql.append(" AND d.status = ?");
            parameters.add(query.status());
        }
        if (query.ownerId() != null) {
            sql.append(" AND d.owner_id = ?");
            parameters.add(query.ownerId());
        }
        if (query.text() != null && !query.text().isBlank()) {
            String like = "%" + query.text().trim().toLowerCase() + "%";
            sql.append(" AND (LOWER(d.title) LIKE ? OR LOWER(d.description) LIKE ?)");
            parameters.add(like);
            parameters.add(like);
        }
        if (query.categoryId() != null) {
            sql.append(" AND d.category_id = ?");
            parameters.add(query.categoryId());
        }
        if (query.tag() != null && !query.tag().isBlank()) {
            sql.append(" AND EXISTS (SELECT 1 FROM dataset_tags dt JOIN tags t ON t.id = dt.tag_id "
                    + "WHERE dt.dataset_id = d.id AND t.name = ?)");
            parameters.add(query.tag().trim());
        }
        if (query.minRating() != null) {
            sql.append(" AND d.rating_avg >= ?");
            parameters.add(query.minRating());
        }
        if (query.minSizeMb() != null) {
            sql.append(" AND d.file_size >= ?");
            parameters.add((long) (query.minSizeMb() * 1024 * 1024));
        }
        if (query.maxSizeMb() != null) {
            sql.append(" AND d.file_size <= ?");
            parameters.add((long) (query.maxSizeMb() * 1024 * 1024));
        }
        if (query.minQuality() != null) {
            sql.append(" AND d.quality_score >= ?");
            parameters.add(query.minQuality());
        }
        if (query.maxQuality() != null) {
            sql.append(" AND d.quality_score <= ?");
            parameters.add(query.maxQuality());
        }
        return sql.toString();
    }

    /** ORDER BY is chosen from a fixed list, never from raw user input. */
    private String orderBy(String sort) {
        if (sort == null) {
            return "d.created_at DESC, d.id DESC";
        }
        return switch (sort) {
            case "oldest" -> "d.created_at ASC, d.id ASC";
            case "downloads" -> "d.download_count DESC, d.id DESC";
            case "rating" -> "d.rating_avg DESC, d.rating_count DESC, d.id DESC";
            case "quality" -> "d.quality_score DESC, d.id DESC";
            case "title" -> "d.title ASC";
            default -> "d.created_at DESC, d.id DESC";
        };
    }

    private void bind(PreparedStatement statement, int index, Object value) throws SQLException {
        if (value instanceof Long longValue) {
            statement.setLong(index, longValue);
        } else if (value instanceof Integer intValue) {
            statement.setInt(index, intValue);
        } else if (value instanceof Double doubleValue) {
            statement.setDouble(index, doubleValue);
        } else {
            statement.setString(index, String.valueOf(value));
        }
    }

    public void updateMetadata(Connection connection, long id, String title, String description,
                               Long categoryId, String license, String source) throws SQLException {
        String sql = """
                UPDATE datasets
                SET title = ?, description = ?, category_id = ?, license = ?, source = ?
                WHERE id = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, title);
            statement.setString(2, description);
            if (categoryId == null) {
                statement.setNull(3, java.sql.Types.BIGINT);
            } else {
                statement.setLong(3, categoryId);
            }
            statement.setString(4, license);
            statement.setString(5, source);
            statement.setLong(6, id);
            statement.executeUpdate();
        }
    }

    public void updateStatus(Connection connection, long id, String status, String reason) throws SQLException {
        String sql = "UPDATE datasets SET status = ?, rejection_reason = ? WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setString(2, reason);
            statement.setLong(3, id);
            statement.executeUpdate();
        }
    }

    public void updateProfileSummary(Connection connection, long id, int rowCount, int columnCount,
                                     int qualityScore, String qualityExplanation) throws SQLException {
        String sql = """
                UPDATE datasets
                SET row_count = ?, column_count = ?, quality_score = ?, quality_explanation = ?
                WHERE id = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, rowCount);
            statement.setInt(2, columnCount);
            statement.setInt(3, qualityScore);
            statement.setString(4, qualityExplanation);
            statement.setLong(5, id);
            statement.executeUpdate();
        }
    }

    public void updateFile(Connection connection, long datasetId, String storedFilename,
                           String filePath, long fileSize, String checksumSha256) throws SQLException {
        String sql = """
                UPDATE dataset_files
                SET stored_filename = ?, file_path = ?, file_size = ?, checksum_sha256 = ?
                WHERE dataset_id = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, storedFilename);
            statement.setString(2, filePath);
            statement.setLong(3, fileSize);
            statement.setString(4, checksumSha256);
            statement.setLong(5, datasetId);
            statement.executeUpdate();
        }
    }

    /** Totals for "my uploads": counts, downloads, average quality and bookmarks received. */
    public java.util.Map<String, Object> ownerStats(Connection connection, long ownerId)
            throws SQLException {
        String sql = """
                SELECT (SELECT COUNT(*) FROM datasets WHERE owner_id = ?) AS uploads,
                       (SELECT COUNT(*) FROM datasets WHERE owner_id = ? AND status = 'APPROVED') AS approved,
                       (SELECT COUNT(*) FROM datasets WHERE owner_id = ? AND status = 'PENDING') AS pending,
                       (SELECT COALESCE(SUM(download_count), 0) FROM datasets WHERE owner_id = ?) AS downloads,
                       (SELECT COALESCE(ROUND(AVG(quality_score), 1), 0) FROM datasets
                        WHERE owner_id = ? AND status = 'APPROVED') AS average_quality,
                       (SELECT COUNT(*) FROM bookmarks b JOIN datasets d ON d.id = b.dataset_id
                        WHERE d.owner_id = ?) AS bookmarks
                """;
        java.util.Map<String, Object> stats = new java.util.LinkedHashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 1; i <= 6; i++) {
                statement.setLong(i, ownerId);
            }
            try (ResultSet rs = statement.executeQuery()) {
                rs.next();
                stats.put("uploads", rs.getLong("uploads"));
                stats.put("approved", rs.getLong("approved"));
                stats.put("pending", rs.getLong("pending"));
                stats.put("downloads", rs.getLong("downloads"));
                stats.put("averageQuality", rs.getDouble("average_quality"));
                stats.put("bookmarks", rs.getLong("bookmarks"));
            }
        }
        return stats;
    }

    public void delete(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM datasets WHERE id = ?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    public void incrementDownloads(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE datasets SET download_count = download_count + 1 WHERE id = ?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    /** Stores the average and the number of ratings that were just computed from the reviews. */
    public void updateRating(Connection connection, long id, double average, int count)
            throws SQLException {
        String sql = "UPDATE datasets SET rating_avg = ?, rating_count = ? WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setDouble(1, average);
            statement.setInt(2, count);
            statement.setLong(3, id);
            statement.executeUpdate();
        }
    }

    /** Recomputes every dataset average in one UPDATE (used after seeding). */
    public void recomputeAllRatings(Connection connection) throws SQLException {
        String sql = """
                UPDATE datasets d SET
                    rating_avg = COALESCE((SELECT AVG(r.rating) FROM reviews r WHERE r.dataset_id = d.id), 0),
                    rating_count = (SELECT COUNT(*) FROM reviews r WHERE r.dataset_id = d.id)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.executeUpdate();
        }
    }

    /** Recomputes every download counter from the downloads log (used after seeding). */
    public void recomputeAllDownloadCounts(Connection connection) throws SQLException {
        String sql = """
                UPDATE datasets d
                SET download_count = (SELECT COUNT(*) FROM downloads dl WHERE dl.dataset_id = d.id)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.executeUpdate();
        }
    }

    /** Datasets bookmarked by a user, newest bookmark first. */
    public List<Dataset> findBookmarked(Connection connection, long userId) throws SQLException {
        String sql = SELECT_COLUMNS
                + " JOIN bookmarks b ON b.dataset_id = d.id AND b.user_id = ?"
                + " WHERE d.status = 'APPROVED' ORDER BY b.created_at DESC";
        List<Dataset> datasets = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    datasets.add(map(rs));
                }
            }
        }
        return datasets;
    }

    public boolean isBookmarked(Connection connection, long userId, long datasetId) throws SQLException {
        String sql = "SELECT 1 FROM bookmarks WHERE user_id = ? AND dataset_id = ? LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, datasetId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Title autocomplete for the search box (AJAX). */
    public List<String> suggestTitles(Connection connection, String query, int limit) throws SQLException {
        String sql = "SELECT title FROM datasets WHERE status = 'APPROVED' AND LOWER(title) LIKE ? "
                + "ORDER BY download_count DESC LIMIT ?";
        List<String> titles = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, "%" + query.toLowerCase() + "%");
            statement.setInt(2, limit);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    titles.add(rs.getString(1));
                }
            }
        }
        return titles;
    }

    private Dataset map(ResultSet rs) throws SQLException {
        long categoryId = rs.getLong("category_id");
        boolean categoryNull = rs.wasNull();
        return new Dataset(
                rs.getLong("id"),
                rs.getLong("owner_id"),
                rs.getString("owner_username"),
                categoryNull ? null : categoryId,
                rs.getString("category_name"),
                rs.getString("title"),
                rs.getString("description"),
                rs.getString("license"),
                rs.getString("source"),
                rs.getString("original_filename"),
                rs.getString("stored_filename"),
                rs.getString("file_path"),
                rs.getLong("file_size"),
                rs.getString("checksum_sha256"),
                rs.getInt("row_count"),
                rs.getInt("column_count"),
                rs.getString("status"),
                rs.getString("rejection_reason"),
                rs.getInt("quality_score"),
                rs.getString("quality_explanation"),
                rs.getInt("download_count"),
                rs.getDouble("rating_avg"),
                rs.getInt("rating_count"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime());
    }

    /** Input for {@link #insert(Connection, DatasetInsert)}. */
    public record DatasetInsert(long ownerId, Long categoryId, String title, String description,
                                String license, String source, int rowCount, int columnCount,
                                String status, int qualityScore, String qualityExplanation) {
    }

    /** The search/filter query. Null fields mean "no filter". */
    public record DatasetQuery(String text, Long categoryId, String tag, Double minRating,
                               Double minSizeMb, Double maxSizeMb, Integer minQuality,
                               Integer maxQuality, String sort, String status, Long ownerId) {
    }
}
