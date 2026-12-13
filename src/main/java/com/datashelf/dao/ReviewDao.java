package com.datashelf.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.datashelf.model.Review;
import org.springframework.stereotype.Repository;

/** JDBC access to the reviews table. */
@Repository
public class ReviewDao {

    private static final String SELECT = """
            SELECT r.id, r.dataset_id, r.user_id, u.username, r.rating, r.review_text,
                   r.created_at, r.updated_at
            FROM reviews r JOIN users u ON u.id = r.user_id
            """;

    public long insert(Connection connection, long datasetId, long userId, int rating, String text)
            throws SQLException {
        String sql = "INSERT INTO reviews (dataset_id, user_id, rating, review_text) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, datasetId);
            statement.setLong(2, userId);
            statement.setInt(3, rating);
            statement.setString(4, text);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    /**
     * Updates the review of one (user, dataset) pair; returns false when the user has not
     * reviewed this dataset yet.
     */
    public boolean update(Connection connection, long datasetId, long userId, int rating, String text)
            throws SQLException {
        String sql = "UPDATE reviews SET rating = ?, review_text = ? WHERE dataset_id = ? AND user_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, rating);
            statement.setString(2, text);
            statement.setLong(3, datasetId);
            statement.setLong(4, userId);
            return statement.executeUpdate() > 0;
        }
    }

    public boolean delete(Connection connection, long datasetId, long userId) throws SQLException {
        String sql = "DELETE FROM reviews WHERE dataset_id = ? AND user_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, datasetId);
            statement.setLong(2, userId);
            return statement.executeUpdate() > 0;
        }
    }

    /** Admin removal of abusive content, by review id. */
    public boolean deleteById(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM reviews WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        }
    }

    public Optional<Review> findByUserAndDataset(Connection connection, long userId, long datasetId)
            throws SQLException {
        String sql = SELECT + " WHERE r.user_id = ? AND r.dataset_id = ? LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, datasetId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public Optional<Review> findById(Connection connection, long id) throws SQLException {
        String sql = SELECT + " WHERE r.id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public List<Review> findPage(Connection connection, long datasetId, int limit, int offset)
            throws SQLException {
        String sql = SELECT + " WHERE r.dataset_id = ? ORDER BY r.created_at DESC LIMIT ? OFFSET ?";
        List<Review> reviews = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, datasetId);
            statement.setInt(2, limit);
            statement.setInt(3, offset);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    reviews.add(map(rs));
                }
            }
        }
        return reviews;
    }

    public long count(Connection connection, long datasetId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM reviews WHERE dataset_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, datasetId);
            try (ResultSet rs = statement.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    /** Every rating of one dataset (used to recompute the average in Java). */
    public List<Integer> findRatings(Connection connection, long datasetId) throws SQLException {
        String sql = "SELECT rating FROM reviews WHERE dataset_id = ?";
        List<Integer> ratings = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, datasetId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    ratings.add(rs.getInt(1));
                }
            }
        }
        return ratings;
    }

    /** Most recent reviews, used by the admin console. */
    public List<Review> findRecent(Connection connection, int limit) throws SQLException {
        String sql = SELECT + " ORDER BY r.created_at DESC LIMIT ?";
        List<Review> reviews = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    reviews.add(map(rs));
                }
            }
        }
        return reviews;
    }

    private Review map(ResultSet rs) throws SQLException {
        LocalDateTime updatedAt = rs.getTimestamp("updated_at").toLocalDateTime();
        return new Review(rs.getLong("id"), rs.getLong("dataset_id"), rs.getLong("user_id"),
                rs.getString("username"), rs.getInt("rating"), rs.getString("review_text"),
                rs.getTimestamp("created_at").toLocalDateTime(), updatedAt);
    }
}
