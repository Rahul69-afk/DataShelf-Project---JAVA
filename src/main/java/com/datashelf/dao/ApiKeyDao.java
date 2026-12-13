package com.datashelf.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Optional;

import com.datashelf.model.ApiKey;
import org.springframework.stereotype.Repository;

/** JDBC access to the api_keys table. */
@Repository
public class ApiKeyDao {

    public Optional<ApiKey> findByKey(Connection connection, String key) throws SQLException {
        String sql = "SELECT id, user_id, api_key, created_at, last_used_at FROM api_keys "
                + "WHERE api_key = ? LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, key);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public Optional<ApiKey> findByUserId(Connection connection, long userId) throws SQLException {
        String sql = "SELECT id, user_id, api_key, created_at, last_used_at FROM api_keys "
                + "WHERE user_id = ? LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public long insert(Connection connection, long userId, String key) throws SQLException {
        String sql = "INSERT INTO api_keys (user_id, api_key) VALUES (?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, userId);
            statement.setString(2, key);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public int deleteByUserId(Connection connection, long userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM api_keys WHERE user_id = ?")) {
            statement.setLong(1, userId);
            return statement.executeUpdate();
        }
    }

    public void touch(Connection connection, long id) throws SQLException {
        String sql = "UPDATE api_keys SET last_used_at = ? WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.valueOf(java.time.LocalDateTime.now()));
            statement.setLong(2, id);
            statement.executeUpdate();
        }
    }

    private ApiKey map(ResultSet rs) throws SQLException {
        Timestamp lastUsed = rs.getTimestamp("last_used_at");
        return new ApiKey(rs.getLong("id"), rs.getLong("user_id"), rs.getString("api_key"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                lastUsed == null ? null : lastUsed.toLocalDateTime());
    }
}
