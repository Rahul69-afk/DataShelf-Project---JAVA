package com.datashelf.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.datashelf.model.Download;
import org.springframework.stereotype.Repository;

/** JDBC access to the downloads log (write per download, read for history and charts). */
@Repository
public class DownloadDao {

    public void insert(Connection connection, long datasetId, Long userId, Long apiKeyId, String clientIp)
            throws SQLException {
        String sql = "INSERT INTO downloads (dataset_id, user_id, api_key_id, client_ip) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, datasetId);
            if (userId == null) {
                statement.setNull(2, java.sql.Types.BIGINT);
            } else {
                statement.setLong(2, userId);
            }
            if (apiKeyId == null) {
                statement.setNull(3, java.sql.Types.BIGINT);
            } else {
                statement.setLong(3, apiKeyId);
            }
            statement.setString(4, clientIp);
            statement.executeUpdate();
        }
    }

    public List<Download> findByUser(Connection connection, long userId, int limit, int offset)
            throws SQLException {
        String sql = """
                SELECT dl.id, dl.dataset_id, d.title, dl.user_id, u.username, dl.api_key_id,
                       dl.client_ip, dl.downloaded_at
                FROM downloads dl
                JOIN datasets d ON d.id = dl.dataset_id
                LEFT JOIN users u ON u.id = dl.user_id
                WHERE dl.user_id = ?
                ORDER BY dl.downloaded_at DESC
                LIMIT ? OFFSET ?
                """;
        List<Download> downloads = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setInt(2, limit);
            statement.setInt(3, offset);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    downloads.add(map(rs));
                }
            }
        }
        return downloads;
    }

    public long countByUser(Connection connection, long userId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM downloads WHERE user_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            try (ResultSet rs = statement.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    /**
     * Downloads of one owner's datasets per ISO week (MySQL YEARWEEK), for the owner chart and
     * the platform analytics chart.
     */
    public List<Map<String, Object>> weeklyForOwner(Connection connection, long ownerId, int weeks)
            throws SQLException {
        String sql = """
                SELECT YEARWEEK(dl.downloaded_at, 1) AS week_key,
                       MIN(DATE(dl.downloaded_at)) AS week_start,
                       COUNT(*) AS downloads
                FROM downloads dl
                JOIN datasets d ON d.id = dl.dataset_id
                WHERE d.owner_id = ? AND dl.downloaded_at >= DATE_SUB(CURDATE(), INTERVAL ? WEEK)
                GROUP BY week_key
                ORDER BY week_key
                """;
        List<Map<String, Object>> points = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ownerId);
            statement.setInt(2, weeks);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    points.add(point(rs.getString("week_start"), rs.getLong("downloads")));
                }
            }
        }
        return points;
    }

    private Download map(ResultSet rs) throws SQLException {
        long userId = rs.getLong("user_id");
        boolean userNull = rs.wasNull();
        long apiKeyId = rs.getLong("api_key_id");
        boolean keyNull = rs.wasNull();
        return new Download(rs.getLong("id"), rs.getLong("dataset_id"), rs.getString("title"),
                userNull ? null : userId, rs.getString("username"), keyNull ? null : apiKeyId,
                rs.getString("client_ip"), rs.getTimestamp("downloaded_at").toLocalDateTime());
    }

    private static Map<String, Object> point(String label, long value) {
        Map<String, Object> point = new LinkedHashMap<>();
        point.put("label", label);
        point.put("value", value);
        return point;
    }
}
