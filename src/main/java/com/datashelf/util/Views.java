package com.datashelf.util;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.datashelf.model.ApiKey;
import com.datashelf.model.Category;
import com.datashelf.model.Dataset;
import com.datashelf.model.DatasetColumn;
import com.datashelf.model.Download;
import com.datashelf.model.Page;
import com.datashelf.model.Review;
import com.datashelf.model.Tag;
import com.datashelf.model.User;

/**
 * Builds the JSON bodies returned by the REST API as ordered maps.
 *
 * <p>Doing the mapping by hand (instead of serialising entities directly) guarantees that
 * password hashes and file paths on disk can never leak into a response, and keeps the JSON
 * shape stable for the front end and for scripts.</p>
 */
public final class Views {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private Views() {
    }

    public static Map<String, Object> user(User user) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", user.id());
        json.put("username", user.username());
        json.put("email", user.email());
        json.put("role", user.role());
        json.put("createdAt", date(user.createdAt()));
        return json;
    }

    public static Map<String, Object> apiKey(ApiKey key) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", key.id());
        json.put("key", key.apiKey());
        json.put("maskedKey", mask(key.apiKey()));
        json.put("createdAt", date(key.createdAt()));
        json.put("lastUsedAt", key.lastUsedAt() == null ? null : date(key.lastUsedAt()));
        return json;
    }

    public static Map<String, Object> category(Category category) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", category.id());
        json.put("name", category.name());
        json.put("description", category.description());
        json.put("datasetCount", category.datasetCount());
        return json;
    }

    public static Map<String, Object> tag(Tag tag) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", tag.id());
        json.put("name", tag.name());
        json.put("datasetCount", tag.datasetCount());
        return json;
    }

    /** Card-sized dataset JSON used by list endpoints. */
    public static Map<String, Object> datasetSummary(Dataset dataset) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", dataset.id());
        json.put("title", dataset.title());
        json.put("description", dataset.description());
        json.put("owner", userRef(dataset.ownerId(), dataset.ownerUsername()));
        json.put("category", dataset.categoryId() == null ? null
                : Map.of("id", dataset.categoryId(), "name", dataset.categoryName()));
        json.put("license", dataset.license());
        json.put("source", dataset.source());
        json.put("rowCount", dataset.rowCount());
        json.put("columnCount", dataset.columnCount());
        json.put("fileSize", dataset.fileSize());
        json.put("qualityScore", dataset.qualityScore());
        json.put("status", dataset.status());
        json.put("downloadCount", dataset.downloadCount());
        json.put("ratingAvg", round(dataset.ratingAvg(), 2));
        json.put("ratingCount", dataset.ratingCount());
        json.put("createdAt", date(dataset.createdAt()));
        return json;
    }

    /** Full dataset JSON for the detail page. */
    public static Map<String, Object> datasetDetail(Dataset dataset, List<String> tags,
                                                    boolean bookmarked, boolean ownedByViewer) {
        Map<String, Object> json = new LinkedHashMap<>(datasetSummary(dataset));
        json.put("tags", tags);
        json.put("originalFilename", dataset.originalFilename());
        json.put("checksumSha256", dataset.checksumSha256());
        json.put("qualityExplanation", dataset.qualityExplanation());
        json.put("rejectionReason", dataset.rejectionReason());
        json.put("bookmarked", bookmarked);
        json.put("ownedByViewer", ownedByViewer);
        json.put("updatedAt", date(dataset.updatedAt()));
        return json;
    }

    public static Map<String, Object> column(DatasetColumn column) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", column.id());
        json.put("position", column.position());
        json.put("name", column.name());
        json.put("detectedType", column.detectedType());
        json.put("typeConfidence", round(column.typeConfidence(), 2));
        json.put("nullCount", column.nullCount());
        json.put("nullPercentage", round(column.nullPercentage(), 2));
        json.put("uniqueCount", column.uniqueCount());
        json.put("min", column.minValue());
        json.put("max", column.maxValue());
        json.put("mean", column.meanValue());
        json.put("median", column.medianValue());
        json.put("stddev", column.stddevValue());
        json.put("topValues", column.topValues());
        json.put("histogram", column.histogram());
        return json;
    }

    public static Map<String, Object> review(Review review) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", review.id());
        json.put("datasetId", review.datasetId());
        json.put("user", Map.of("id", review.userId(), "username", review.username()));
        json.put("rating", review.rating());
        json.put("review", review.reviewText());
        json.put("createdAt", date(review.createdAt()));
        json.put("updatedAt", date(review.updatedAt()));
        return json;
    }

    public static Map<String, Object> download(Download download) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", download.id());
        json.put("datasetId", download.datasetId());
        json.put("datasetTitle", download.datasetTitle());
        json.put("user", download.userId() == null ? null
                : Map.of("id", download.userId(), "username", download.username()));
        json.put("viaApiKey", download.apiKeyId() != null);
        json.put("downloadedAt", date(download.downloadedAt()));
        return json;
    }

    public static <T> Map<String, Object> page(Page<T> page, Function<T, Map<String, Object>> mapper) {
        List<Map<String, Object>> content = new ArrayList<>(page.content().size());
        for (T item : page.content()) {
            content.add(mapper.apply(item));
        }
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("content", content);
        json.put("page", page.page());
        json.put("size", page.size());
        json.put("total", page.total());
        json.put("totalPages", page.totalPages());
        return json;
    }

    public static String date(java.time.LocalDateTime value) {
        return value == null ? null : value.format(DATE);
    }

    public static double round(double value, int decimals) {
        double factor = Math.pow(10, decimals);
        return Math.round(value * factor) / factor;
    }

    private static Map<String, Object> userRef(long id, String username) {
        Map<String, Object> ref = new LinkedHashMap<>();
        ref.put("id", id);
        ref.put("username", username);
        return ref;
    }

    private static String mask(String key) {
        if (key == null || key.length() < 12) {
            return "****";
        }
        return key.substring(0, 8) + "..." + key.substring(key.length() - 4);
    }
}
