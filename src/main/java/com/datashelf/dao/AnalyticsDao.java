package com.datashelf.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Repository;

/**
 * Platform-wide analytics, all computed by MySQL (GROUP BY) rather than in Java:
 * uploads per week, downloads per category, top datasets, average quality per category and
 * the most active contributors.
 */
@Repository
public class AnalyticsDao {

    public Map<String, Object> overview(Connection connection) throws SQLException {
        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("datasets", scalar(connection,
                "SELECT COUNT(*) FROM datasets WHERE status = 'APPROVED'"));
        overview.put("pending", scalar(connection,
                "SELECT COUNT(*) FROM datasets WHERE status = 'PENDING'"));
        overview.put("members", scalar(connection, "SELECT COUNT(*) FROM users"));
        overview.put("downloads", scalar(connection, "SELECT COUNT(*) FROM downloads"));
        overview.put("reviews", scalar(connection, "SELECT COUNT(*) FROM reviews"));
        overview.put("averageQuality", scalarDouble(connection,
                "SELECT COALESCE(AVG(quality_score), 0) FROM datasets WHERE status = 'APPROVED'"));
        return overview;
    }

    /** Uploads per ISO week for the last 12 weeks. */
    public List<Map<String, Object>> uploadsPerWeek(Connection connection) throws SQLException {
        String sql = """
                SELECT YEARWEEK(created_at, 1) AS week_key,
                       MIN(DATE(created_at)) AS week_start,
                       COUNT(*) AS uploads
                FROM datasets
                WHERE created_at >= DATE_SUB(CURDATE(), INTERVAL 12 WEEK)
                GROUP BY week_key
                ORDER BY week_key
                """;
        List<Map<String, Object>> points = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                points.add(point(rs.getString("week_start"), rs.getLong("uploads")));
            }
        }
        return points;
    }

    /** Downloads per category (approved datasets only). */
    public List<Map<String, Object>> downloadsPerCategory(Connection connection) throws SQLException {
        String sql = """
                SELECT COALESCE(c.name, 'Uncategorised') AS label, COUNT(dl.id) AS downloads
                FROM datasets d
                LEFT JOIN categories c ON c.id = d.category_id
                LEFT JOIN downloads dl ON dl.dataset_id = d.id
                WHERE d.status = 'APPROVED'
                GROUP BY c.name
                ORDER BY downloads DESC
                """;
        List<Map<String, Object>> points = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                points.add(point(rs.getString("label"), rs.getLong("downloads")));
            }
        }
        return points;
    }

    /** Top datasets by downloads. */
    public List<Map<String, Object>> topDatasets(Connection connection, int limit)
            throws SQLException {
        String sql = """
                SELECT d.id, d.title, d.download_count, d.rating_avg, d.quality_score, u.username
                FROM datasets d JOIN users u ON u.id = d.owner_id
                WHERE d.status = 'APPROVED'
                ORDER BY d.download_count DESC, d.id DESC
                LIMIT ?
                """;
        List<Map<String, Object>> rows = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getLong("id"));
                    row.put("title", rs.getString("title"));
                    row.put("owner", rs.getString("username"));
                    row.put("downloadCount", rs.getLong("download_count"));
                    row.put("ratingAvg", Math.round(rs.getDouble("rating_avg") * 100) / 100.0);
                    row.put("qualityScore", rs.getInt("quality_score"));
                    rows.add(row);
                }
            }
        }
        return rows;
    }

    /** Average quality score per category (GROUP BY + AVG). */
    public List<Map<String, Object>> qualityByCategory(Connection connection) throws SQLException {
        String sql = """
                SELECT COALESCE(c.name, 'Uncategorised') AS label,
                       ROUND(AVG(d.quality_score), 1) AS average_quality,
                       COUNT(*) AS datasets
                FROM datasets d
                LEFT JOIN categories c ON c.id = d.category_id
                WHERE d.status = 'APPROVED'
                GROUP BY c.name
                ORDER BY average_quality DESC
                """;
        List<Map<String, Object>> rows = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("label", rs.getString("label"));
                row.put("value", rs.getDouble("average_quality"));
                row.put("datasets", rs.getLong("datasets"));
                rows.add(row);
            }
        }
        return rows;
    }

    /** Most active contributors: uploads plus the downloads their datasets received. */
    public List<Map<String, Object>> contributors(Connection connection, int limit)
            throws SQLException {
        String sql = """
                SELECT u.id, u.username,
                       COUNT(DISTINCT d.id) AS uploads,
                       COALESCE(SUM(d.download_count), 0) AS downloads,
                       COALESCE(ROUND(AVG(d.quality_score), 1), 0) AS average_quality
                FROM users u
                JOIN datasets d ON d.owner_id = u.id
                WHERE d.status = 'APPROVED'
                GROUP BY u.id, u.username
                ORDER BY downloads DESC, uploads DESC
                LIMIT ?
                """;
        List<Map<String, Object>> rows = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getLong("id"));
                    row.put("username", rs.getString("username"));
                    row.put("uploads", rs.getLong("uploads"));
                    row.put("downloads", rs.getLong("downloads"));
                    row.put("averageQuality", rs.getDouble("average_quality"));
                    rows.add(row);
                }
            }
        }
        return rows;
    }

    private long scalar(Connection connection, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private double scalarDouble(Connection connection, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            rs.next();
            return Math.round(rs.getDouble(1) * 10) / 10.0;
        }
    }

    private static Map<String, Object> point(String label, long value) {
        Map<String, Object> point = new LinkedHashMap<>();
        point.put("label", label);
        point.put("value", value);
        return point;
    }
}
