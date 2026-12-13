package com.datashelf.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.datashelf.model.DatasetColumn;
import com.datashelf.model.HistogramBin;
import com.datashelf.model.ValueCount;
import com.datashelf.profiler.ColumnProfile;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;

/**
 * JDBC access to dataset_columns.
 *
 * <p>Column profiles are written with ONE batch: addBatch() per column, executeBatch() once.
 * That turns N round trips into a single network call, which matters for wide files.</p>
 */
@Repository
public class DatasetColumnDao {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final TypeReference<List<ValueCount>> TOP_VALUES = new TypeReference<>() {
    };
    private static final TypeReference<List<HistogramBin>> HISTOGRAM = new TypeReference<>() {
    };

    /** Batch insert of every column profile of a dataset. */
    public void insertBatch(Connection connection, long datasetId, List<ColumnProfile> columns)
            throws SQLException {
        String sql = """
                INSERT INTO dataset_columns
                    (dataset_id, position, column_name, detected_type, type_confidence,
                     null_count, null_percentage, unique_count, min_value, max_value,
                     mean_value, median_value, stddev_value, top_values, histogram)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (ColumnProfile column : columns) {
                statement.setLong(1, datasetId);
                statement.setInt(2, column.position());
                statement.setString(3, column.name());
                statement.setString(4, column.type().name());
                statement.setDouble(5, column.typeConfidence());
                statement.setInt(6, column.nullCount());
                statement.setDouble(7, column.nullPercentage());
                statement.setInt(8, column.uniqueCount());
                statement.setString(9, column.minValue());
                statement.setString(10, column.maxValue());
                setNullable(statement, 11, column.mean());
                setNullable(statement, 12, column.median());
                setNullable(statement, 13, column.stddev());
                statement.setString(14, toJson(column.topValues()));
                statement.setString(15, toJson(column.histogram()));
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    public List<DatasetColumn> findByDataset(Connection connection, long datasetId) throws SQLException {
        String sql = """
                SELECT id, dataset_id, position, column_name, detected_type, type_confidence,
                       null_count, null_percentage, unique_count, min_value, max_value,
                       mean_value, median_value, stddev_value, top_values, histogram
                FROM dataset_columns
                WHERE dataset_id = ?
                ORDER BY position
                """;
        List<DatasetColumn> columns = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, datasetId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    columns.add(map(rs));
                }
            }
        }
        return columns;
    }

    public void deleteByDataset(Connection connection, long datasetId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("DELETE FROM dataset_columns WHERE dataset_id = ?")) {
            statement.setLong(1, datasetId);
            statement.executeUpdate();
        }
    }

    private DatasetColumn map(ResultSet rs) throws SQLException {
        return new DatasetColumn(
                rs.getLong("id"),
                rs.getLong("dataset_id"),
                rs.getInt("position"),
                rs.getString("column_name"),
                rs.getString("detected_type"),
                rs.getDouble("type_confidence"),
                rs.getInt("null_count"),
                rs.getDouble("null_percentage"),
                rs.getInt("unique_count"),
                rs.getString("min_value"),
                rs.getString("max_value"),
                nullableDouble(rs, "mean_value"),
                nullableDouble(rs, "median_value"),
                nullableDouble(rs, "stddev_value"),
                fromJson(rs.getString("top_values"), TOP_VALUES),
                fromJson(rs.getString("histogram"), HISTOGRAM));
    }

    private static void setNullable(PreparedStatement statement, int index, Double value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, java.sql.Types.DECIMAL);
        } else {
            statement.setDouble(index, value);
        }
    }

    private static Double nullableDouble(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }

    private static String toJson(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise column profile", e);
        }
    }

    private static <T> List<T> fromJson(String json, TypeReference<List<T>> type) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return JSON.readValue(json, type);
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }
}
