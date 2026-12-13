package com.datashelf.controller;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import com.datashelf.dao.DatasetDao;
import com.datashelf.exception.NotFoundException;
import com.datashelf.model.Dataset;
import com.datashelf.model.Page;
import com.datashelf.service.ApiKeyContext;
import com.datashelf.service.DatasetService;
import com.datashelf.service.DownloadTicket;
import com.datashelf.util.Views;
import com.datashelf.web.ApiKeyInterceptor;
import com.datashelf.web.SessionAuth;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only API for scripts (a Python notebook, curl, ...).
 *
 * <p>Every request must carry {@code X-API-Key: <key>}. The interceptor resolves the key,
 * applies the 60 requests/minute limit and stores the owner on the request; downloads are logged
 * against the key so the owner's download chart includes script access.</p>
 */
@RestController
@RequestMapping("/api/v1")
public class ApiV1Controller {

    private final DatasetService datasetService;
    private final SessionAuth sessionAuth;

    public ApiV1Controller(DatasetService datasetService, SessionAuth sessionAuth) {
        this.datasetService = datasetService;
        this.sessionAuth = sessionAuth;
    }

    @GetMapping("/me")
    public Map<String, Object> me(HttpServletRequest request) {
        ApiKeyContext context = context(request);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("user", Map.of("id", context.user().id(), "username", context.user().username()));
        json.put("rateLimitPerMinute", 60);
        return json;
    }

    @GetMapping("/datasets")
    public Map<String, Object> datasets(@RequestParam(required = false) String q,
                                         @RequestParam(required = false) Long category,
                                         @RequestParam(required = false) String tag,
                                         @RequestParam(defaultValue = "newest") String sort,
                                         @RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "20") int size) {
        DatasetDao.DatasetQuery query = new DatasetDao.DatasetQuery(q, category, tag, null,
                null, null, null, null, sort, "APPROVED", null);
        Page<Dataset> datasets = datasetService.list(query, page, size);
        return Views.page(datasets, Views::datasetSummary);
    }

    @GetMapping("/datasets/{id}")
    public Map<String, Object> dataset(@PathVariable long id) {
        return datasetService.detail(id, null);
    }

    @GetMapping("/datasets/{id}/preview")
    public Map<String, Object> preview(@PathVariable long id,
                                        @RequestParam(defaultValue = "20") int rows) {
        return datasetService.preview(id, rows, null);
    }

    @GetMapping("/datasets/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable long id, HttpServletRequest request) {
        ApiKeyContext context = context(request);
        DownloadTicket ticket = datasetService.prepareDownload(id, context.user(),
                context.key().id(), request.getRemoteAddr());
        Path path = ticket.path();
        if (!Files.isReadable(path)) {
            throw new NotFoundException("The stored CSV file is missing on disk.");
        }
        String filename = ticket.dataset().title().replaceAll("[^A-Za-z0-9 _.-]", "_") + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(filename, StandardCharsets.UTF_8).build().toString())
                .header("X-Checksum-Sha256", ticket.dataset().checksumSha256())
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(new FileSystemResource(path));
    }

    private ApiKeyContext context(HttpServletRequest request) {
        Object value = request.getAttribute(ApiKeyInterceptor.ATTRIBUTE);
        if (!(value instanceof ApiKeyContext context)) {
            // The interceptor always runs first; this is only a safety net.
            return new ApiKeyContext(null, sessionAuth.requireUser(request));
        }
        return context;
    }
}
