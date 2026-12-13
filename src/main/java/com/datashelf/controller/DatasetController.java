package com.datashelf.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import com.datashelf.dao.DatasetDao;
import com.datashelf.model.Dataset;
import com.datashelf.model.Page;
import com.datashelf.model.User;
import com.datashelf.service.DatasetService;
import com.datashelf.service.DownloadTicket;
import com.datashelf.exception.NotFoundException;
import com.datashelf.util.Views;
import com.datashelf.web.SessionAuth;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Dataset REST endpoints (multipart upload, JSON elsewhere). */
@RestController
@RequestMapping("/api/datasets")
public class DatasetController {

    private final DatasetService datasetService;
    private final SessionAuth sessionAuth;

    public DatasetController(DatasetService datasetService, SessionAuth sessionAuth) {
        this.datasetService = datasetService;
        this.sessionAuth = sessionAuth;
    }

    /** Multipart upload: file + metadata; the response already contains the full profile. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "tags", required = false) String tags,
            @RequestParam(value = "license", required = false) String license,
            @RequestParam(value = "source", required = false) String source,
            HttpServletRequest request) {
        User user = sessionAuth.requireUser(request);
        String resolvedTitle = (title == null || title.isBlank())
                ? fallbackTitle(file.getOriginalFilename()) : title;
        Map<String, Object> dataset = datasetService.create(file, resolvedTitle, description,
                category, tags, license, source, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(dataset);
    }

    /** Browse + search. Only APPROVED datasets are public. */
    @GetMapping
    public Map<String, Object> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long category,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) Double minRating,
            @RequestParam(required = false) Double minSizeMb,
            @RequestParam(required = false) Double maxSizeMb,
            @RequestParam(required = false) Integer minQuality,
            @RequestParam(required = false) Integer maxQuality,
            @RequestParam(defaultValue = "newest") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        DatasetDao.DatasetQuery query = new DatasetDao.DatasetQuery(q, category, tag, minRating,
                minSizeMb, maxSizeMb, minQuality, maxQuality, sort, "APPROVED", null);
        Page<Dataset> datasets = datasetService.list(query, page, size);
        return Views.page(datasets, Views::datasetSummary);
    }

    /** Autocomplete for the search box. */
    @GetMapping("/suggest")
    public Map<String, Object> suggest(@RequestParam(required = false) String q) {
        return Map.of("suggestions", datasetService.suggestTitles(q));
    }

    /** Schema comparison of two approved datasets. */
    @GetMapping("/compare")
    public Map<String, Object> compare(@RequestParam long a, @RequestParam long b) {
        return datasetService.compare(a, b);
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable long id, HttpServletRequest request) {
        User viewer = sessionAuth.current(request);
        return datasetService.detail(id, viewer);
    }

    @GetMapping("/{id}/profile")
    public Map<String, Object> profile(@PathVariable long id, HttpServletRequest request) {
        return datasetService.profile(id, sessionAuth.current(request));
    }

    @GetMapping("/{id}/preview")
    public Map<String, Object> preview(@PathVariable long id,
                                        @RequestParam(required = false) Integer rows,
                                        HttpServletRequest request) {
        return datasetService.preview(id, rows, sessionAuth.current(request));
    }

    /** Streams the CSV and logs the download (session users and API keys alike). */
    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable long id, HttpServletRequest request) {
        User viewer = sessionAuth.current(request);
        DownloadTicket ticket = datasetService.prepareDownload(id, viewer, null,
                request.getRemoteAddr());
        Path path = ticket.path();
        if (!Files.isReadable(path)) {
            throw new NotFoundException("The stored CSV file is missing on disk.");
        }
        String filename = ticket.dataset().title().replaceAll("[^A-Za-z0-9 _.-]", "_") + ".csv";
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("X-Checksum-Sha256", ticket.dataset().checksumSha256())
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(new FileSystemResource(path));
    }

    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable long id, @RequestBody UpdateRequest body,
                                       HttpServletRequest request) {
        User user = sessionAuth.requireUser(request);
        return datasetService.update(id, body.title(), body.description(), body.category(),
                body.tags(), body.license(), body.source(), user);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id, HttpServletRequest request) {
        User user = sessionAuth.requireUser(request);
        datasetService.delete(id, user);
        return ResponseEntity.noContent().build();
    }

    private String fallbackTitle(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "Untitled dataset";
        }
        String name = originalFilename.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        name = name.replace('_', ' ').replace('-', ' ').trim();
        return name.isEmpty() ? "Untitled dataset" : name;
    }

    public record UpdateRequest(String title, String description, String category, String tags,
                                String license, String source) {
    }
}
