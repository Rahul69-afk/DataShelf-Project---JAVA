package com.datashelf.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import com.datashelf.model.Tag;
import org.springframework.stereotype.Repository;

/** JDBC access to tags and the dataset_tags join table. */
@Repository
public class TagDao {

    /** Every tag with the number of APPROVED datasets that use it. */
    public List<Tag> findAll(Connection connection) throws SQLException {
        String sql = """
                SELECT t.id, t.name, COUNT(dt.dataset_id) AS dataset_count
                FROM tags t
                LEFT JOIN dataset_tags dt ON dt.tag_id = t.id
                LEFT JOIN datasets d ON d.id = dt.dataset_id AND d.status = 'APPROVED'
                GROUP BY t.id, t.name
                ORDER BY dataset_count DESC, t.name
                """;
        List<Tag> tags = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                tags.add(new Tag(rs.getLong("id"), rs.getString("name"), rs.getInt("dataset_count")));
            }
        }
        return tags;
    }

    /** Returns the tag id, creating the tag when it does not exist yet. */
    public long findOrCreate(Connection connection, String name) throws SQLException {
        String select = "SELECT id FROM tags WHERE name = ?";
        try (PreparedStatement statement = connection.prepareStatement(select)) {
            statement.setString(1, name);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        }
        String insert = "INSERT INTO tags (name) VALUES (?)";
        try (PreparedStatement statement = connection.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public List<String> findNamesByDataset(Connection connection, long datasetId) throws SQLException {
        String sql = "SELECT t.name FROM tags t JOIN dataset_tags dt ON dt.tag_id = t.id "
                + "WHERE dt.dataset_id = ? ORDER BY t.name";
        List<String> names = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, datasetId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    names.add(rs.getString(1));
                }
            }
        }
        return names;
    }

    /** Links a dataset and a tag; INSERT IGNORE keeps re-uploading the same tag harmless. */
    public void link(Connection connection, long datasetId, long tagId) throws SQLException {
        String sql = "INSERT IGNORE INTO dataset_tags (dataset_id, tag_id) VALUES (?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, datasetId);
            statement.setLong(2, tagId);
            statement.executeUpdate();
        }
    }

    public void unlinkAll(Connection connection, long datasetId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("DELETE FROM dataset_tags WHERE dataset_id = ?")) {
            statement.setLong(1, datasetId);
            statement.executeUpdate();
        }
    }

    /** Admin removal of a tag; the join rows disappear through ON DELETE CASCADE. */
    public boolean deleteById(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM tags WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        }
    }

    /** Autocomplete suggestions for tag names. */
    public List<String> suggest(Connection connection, String query, int limit) throws SQLException {
        String sql = "SELECT name FROM tags WHERE name LIKE ? ORDER BY name LIMIT ?";
        List<String> names = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, query + "%");
            statement.setInt(2, limit);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    names.add(rs.getString(1));
                }
            }
        }
        return names;
    }
}
