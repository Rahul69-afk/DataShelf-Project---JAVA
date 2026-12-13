package com.datashelf.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.datashelf.model.Category;
import org.springframework.stereotype.Repository;

/** JDBC access to the categories table. */
@Repository
public class CategoryDao {

    /** Every category with the number of APPROVED datasets in it (GROUP BY + LEFT JOIN). */
    public List<Category> findAll(Connection connection) throws SQLException {
        String sql = """
                SELECT c.id, c.name, c.description, COUNT(d.id) AS dataset_count
                FROM categories c
                LEFT JOIN datasets d ON d.category_id = c.id AND d.status = 'APPROVED'
                GROUP BY c.id, c.name, c.description
                ORDER BY c.name
                """;
        List<Category> categories = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                categories.add(new Category(rs.getLong("id"), rs.getString("name"),
                        rs.getString("description"), rs.getInt("dataset_count")));
            }
        }
        return categories;
    }

    public Optional<Category> findById(Connection connection, long id) throws SQLException {
        String sql = "SELECT id, name, description FROM categories WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(new Category(rs.getLong("id"), rs.getString("name"),
                        rs.getString("description"), 0)) : Optional.empty();
            }
        }
    }

    public Optional<Category> findByName(Connection connection, String name) throws SQLException {
        String sql = "SELECT id, name, description FROM categories WHERE name = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(new Category(rs.getLong("id"), rs.getString("name"),
                        rs.getString("description"), 0)) : Optional.empty();
            }
        }
    }

    public long insert(Connection connection, String name, String description) throws SQLException {
        String sql = "INSERT INTO categories (name, description) VALUES (?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, description);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public void update(Connection connection, long id, String name, String description) throws SQLException {
        String sql = "UPDATE categories SET name = ?, description = ? WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            statement.setString(2, description);
            statement.setLong(3, id);
            statement.executeUpdate();
        }
    }

    public void delete(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM categories WHERE id = ?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }
}
