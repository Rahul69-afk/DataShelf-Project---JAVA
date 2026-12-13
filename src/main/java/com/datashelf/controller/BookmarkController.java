package com.datashelf.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import com.datashelf.exception.ValidationException;
import com.datashelf.model.Dataset;
import com.datashelf.model.User;
import com.datashelf.service.BookmarkService;
import com.datashelf.util.Views;
import com.datashelf.web.SessionAuth;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Favourites (bookmarks) for the logged-in member. */
@RestController
@RequestMapping("/api/bookmarks")
public class BookmarkController {

    private final BookmarkService bookmarkService;
    private final SessionAuth sessionAuth;

    public BookmarkController(BookmarkService bookmarkService, SessionAuth sessionAuth) {
        this.bookmarkService = bookmarkService;
        this.sessionAuth = sessionAuth;
    }

    @GetMapping
    public Map<String, Object> list(HttpServletRequest request) {
        User user = sessionAuth.requireUser(request);
        List<Dataset> datasets = bookmarkService.list(user);
        List<Map<String, Object>> content = datasets.stream()
                .map(Views::datasetSummary).toList();
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("content", content);
        json.put("total", content.size());
        return json;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> add(@RequestBody BookmarkRequest body,
                                                    HttpServletRequest request) {
        User user = sessionAuth.requireUser(request);
        if (body.datasetId() == null) {
            throw new ValidationException("datasetId is required.");
        }
        bookmarkService.add(body.datasetId(), user);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("message", "Added to your favourites.");
        json.put("bookmarked", true);
        return ResponseEntity.status(HttpStatus.CREATED).body(json);
    }

    @DeleteMapping("/{datasetId}")
    public ResponseEntity<Void> remove(@PathVariable long datasetId, HttpServletRequest request) {
        User user = sessionAuth.requireUser(request);
        bookmarkService.remove(datasetId, user);
        return ResponseEntity.noContent().build();
    }

    public record BookmarkRequest(Long datasetId) {
    }
}
