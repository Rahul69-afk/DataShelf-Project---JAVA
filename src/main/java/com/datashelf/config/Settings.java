package com.datashelf.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Typed view of the "datashelf.*" settings from application.properties.
 * Uploaded CSV files and the sample datasets are stored in {@link #uploadDir()}.
 */
@Component
public class Settings {

    private final Path uploadDir;
    private final long maxFileBytes;
    private final int previewMaxRows;
    private final int apiRateLimitPerMinute;
    private final int pageSizeDefault;
    private final int pageSizeMax;

    public Settings(@Value("${datashelf.upload-dir}") String uploadDir,
                    @Value("${datashelf.max-file-bytes}") long maxFileBytes,
                    @Value("${datashelf.preview-max-rows}") int previewMaxRows,
                    @Value("${datashelf.api-rate-limit}") int apiRateLimitPerMinute,
                    @Value("${datashelf.page-size-default}") int pageSizeDefault,
                    @Value("${datashelf.page-size-max}") int pageSizeMax) {
        this.uploadDir = Path.of(uploadDir).toAbsolutePath().normalize();
        this.maxFileBytes = maxFileBytes;
        this.previewMaxRows = previewMaxRows;
        this.apiRateLimitPerMinute = apiRateLimitPerMinute;
        this.pageSizeDefault = pageSizeDefault;
        this.pageSizeMax = pageSizeMax;
        createUploadDir();
    }

    private void createUploadDir() {
        try {
            Files.createDirectories(uploadDir);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create upload directory " + uploadDir, e);
        }
    }

    public Path uploadDir() {
        return uploadDir;
    }

    public long maxFileBytes() {
        return maxFileBytes;
    }

    public int previewMaxRows() {
        return previewMaxRows;
    }

    public int apiRateLimitPerMinute() {
        return apiRateLimitPerMinute;
    }

    public int pageSizeDefault() {
        return pageSizeDefault;
    }

    public int pageSizeMax() {
        return pageSizeMax;
    }
}
