package com.datashelf.service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;

import com.datashelf.config.Settings;
import com.datashelf.exception.ForbiddenException;
import com.datashelf.exception.PayloadTooLargeException;
import com.datashelf.exception.UnsupportedMediaTypeException;
import com.datashelf.exception.ValidationException;
import com.datashelf.util.Hashing;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Moves uploads into the {@code uploads/} folder under a random name.
 *
 * <p>The original file name is kept only as display metadata. The file on disk is always
 * named {@code <32 random hex chars>.csv}, so a name like
 * {@code ../../application.properties} (path traversal) cannot influence where the bytes
 * are written. {@link #resolve(String)} repeats the check when a stored path is read back.</p>
 */
@Service
public class FileStorageService {

    private final Settings settings;

    public FileStorageService(Settings settings) {
        this.settings = settings;
    }

    public StoredFile store(MultipartFile upload) {
        if (upload == null || upload.isEmpty()) {
            throw new ValidationException("Please choose a CSV file to upload.");
        }
        if (upload.getSize() > settings.maxFileBytes()) {
            throw new PayloadTooLargeException("The file is too large. Maximum size is "
                    + (settings.maxFileBytes() / (1024 * 1024)) + " MB.");
        }

        String originalFilename = sanitizeDisplayName(upload.getOriginalFilename());
        if (!originalFilename.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new UnsupportedMediaTypeException("Only .csv files are accepted.");
        }

        String storedFilename = Hashing.randomHex(16) + ".csv";
        Path target = settings.uploadDir().resolve(storedFilename);
        try {
            upload.transferTo(target);
        } catch (IOException e) {
            throw new ValidationException("The upload could not be saved. Please try again.");
        }

        try {
            String checksum = Hashing.sha256Hex(target);
            return new StoredFile(originalFilename, storedFilename,
                    "uploads/" + storedFilename, target.toFile().length(), checksum);
        } catch (IOException e) {
            deleteQuietly(target);
            throw new ValidationException("The upload could not be read back. Please try again.");
        }
    }

    /**
     * Maps a stored path such as {@code uploads/abc.csv} to the configured upload folder.
     * Only the last segment is used, so a stored path can never point outside that folder.
     * This keeps the app correct when {@code DATASHELF_UPLOAD_DIR} is not the local folder.
     */
    public Path resolve(String relativePath) {
        Path fileName = Path.of(relativePath).getFileName();
        if (fileName == null) {
            throw new ForbiddenException("That file location is not allowed.");
        }
        Path resolved = settings.uploadDir().resolve(fileName).toAbsolutePath().normalize();
        if (!resolved.startsWith(settings.uploadDir())) {
            throw new ForbiddenException("That file location is not allowed.");
        }
        return resolved;
    }

    public void deleteQuietly(Path path) {
        try {
            if (path != null) {
                java.nio.file.Files.deleteIfExists(path);
            }
        } catch (IOException ignored) {
            // A missing file must never make an API call fail.
        }
    }

    public void deleteQuietly(StoredFile stored) {
        deleteQuietly(settings.uploadDir().resolve(stored.storedFilename()));
    }

    /** Keeps only the last path segment, strips control characters and enforces 255 chars. */
    static String sanitizeDisplayName(String original) {
        if (original == null || original.isBlank()) {
            return "dataset.csv";
        }
        String name = original.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[\\p{Cntrl}]", "").trim();
        if (name.isEmpty()) {
            return "dataset.csv";
        }
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }
}
