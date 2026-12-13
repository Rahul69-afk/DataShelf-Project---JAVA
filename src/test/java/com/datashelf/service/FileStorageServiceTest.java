package com.datashelf.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Uploaded file names are display metadata only; the file on disk always gets a random name.
 * These tests prove that a hostile name cannot keep its directory part.
 */
class FileStorageServiceTest {

    @Test
    void keepsOnlyTheLastSegment() {
        assertEquals("passwd.csv", FileStorageService.sanitizeDisplayName("../../etc/passwd.csv"));
        assertEquals("marks.csv", FileStorageService.sanitizeDisplayName("C:\\Users\\ragul\\marks.csv"));
        assertEquals("student_marks.csv", FileStorageService.sanitizeDisplayName("/tmp/student_marks.csv"));
    }

    @Test
    void stripsControlCharacters() {
        assertEquals("marks.csv", FileStorageService.sanitizeDisplayName("ma\trks.csv"));
        assertEquals("notes.csv", FileStorageService.sanitizeDisplayName("notes.csv\n"));
    }

    @Test
    void emptyOrMissingNameFallsBack() {
        assertEquals("dataset.csv", FileStorageService.sanitizeDisplayName(null));
        assertEquals("dataset.csv", FileStorageService.sanitizeDisplayName("   "));
        assertEquals("dataset.csv", FileStorageService.sanitizeDisplayName("../../"));
    }

    @Test
    void longNamesAreCutButKeepTheExtension() {
        String name = "a".repeat(400) + ".csv";
        String sanitized = FileStorageService.sanitizeDisplayName(name);
        assertEquals(255, sanitized.length());
        assertEquals(".csv", sanitized.substring(sanitized.length() - 4));
    }
}
