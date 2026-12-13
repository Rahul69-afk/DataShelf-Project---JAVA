package com.datashelf.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

/** JDBC access to the bookmarks table. */
@Repository
public class BookmarkDao {

    /** Adds a bookmark; returns false when it was already there (unique key protects us). */
    public boolean add(Connection connection, long userId, long datasetId) throws SQLException {
        String sql = "INSERT IGNORE INTO bookmarks (user_id, dataset_id) VALUES (?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, datasetId);
            return statement.executeUpdate() > 0;
        }
    }

    public boolean remove(Connection connection, long userId, long datasetId) throws SQLException {
        String sql = "DELETE FROM bookmarks WHERE user_id = ? AND dataset_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, datasetId);
            return statement.executeUpdate() > 0;
        }
    }

    public boolean exists(Connection connection, long userId, long datasetId) throws SQLException {
        String sql = "SELECT 1 FROM bookmarks WHERE user_id = ? AND dataset_id = ? LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, datasetId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        }
    }

    public List<Long> findDatasetIds(Connection connection, long userId) throws SQLException {
        String sql = "SELECT dataset_id FROM bookmarks WHERE user_id = ? ORDER BY created_at DESC";
        List<Long> ids = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
        }
        return ids;
    }
}
