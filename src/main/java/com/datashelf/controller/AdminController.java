package com.datashelf.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import com.datashelf.model.Dataset;
import com.datashelf.model.Page;
import com.datashelf.model.User;
import com.datashelf.service.DatasetService;
import com.datashelf.service.ReviewService;
import com.datashelf.service.TagService;
import com.datashelf.util.Views;
import com.datashelf.web.SessionAuth;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Moderation console: the queue of pending uploads, approve/reject, remove abusive reviews. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final DatasetService datasetService;
    private final ReviewService reviewService;
    private final TagService tagService;
    private final SessionAuth sessionAuth;

    public AdminController(DatasetService datasetService, ReviewService reviewService,
                           TagService tagService, SessionAuth sessionAuth) {
        this.datasetService = datasetService;
        this.reviewService = reviewService;
        this.tagService = tagService;
        this.sessionAuth = sessionAuth;
    }

    @GetMapping("/moderation")
    public Map<String, Object> moderation(@RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "20") int size,
                                            HttpServletRequest request) {
        sessionAuth.requireAdmin(request);
        Page<Dataset> pending = datasetService.moderation(page, size);
        return Views.page(pending, Views::datasetSummary);
    }

    @PostMapping("/datasets/{id}/approve")
    public Map<String, Object> approve(@PathVariable long id, HttpServletRequest request) {
        User admin = sessionAuth.requireAdmin(request);
        Map<String, Object> dataset = datasetService.approve(id, admin);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("message", "Dataset approved and now visible in search.");
        json.put("dataset", dataset);
        return json;
    }

    @PostMapping("/datasets/{id}/reject")
    public Map<String, Object> reject(@PathVariable long id,
                                       @RequestBody(required = false) RejectRequest body,
                                       HttpServletRequest request) {
        User admin = sessionAuth.requireAdmin(request);
        String reason = body == null ? null : body.reason();
        Map<String, Object> dataset = datasetService.reject(id, reason, admin);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("message", "Dataset rejected. The owner can see the reason.");
        json.put("dataset", dataset);
        return json;
    }

    /** Removes a tag (admins manage the tag list). */
    @DeleteMapping("/tags/{tagId}")
    public ResponseEntity<Void> deleteTag(@PathVariable long tagId, HttpServletRequest request) {
        sessionAuth.requireAdmin(request);
        tagService.delete(tagId);
        return ResponseEntity.noContent().build();
    }

    /** Removes an abusive review (and recomputes the dataset average). */
    @DeleteMapping("/reviews/{reviewId}")
    public ResponseEntity<Void> deleteReview(@PathVariable long reviewId,
                                              HttpServletRequest request) {
        sessionAuth.requireAdmin(request);
        reviewService.adminDelete(reviewId);
        return ResponseEntity.noContent().build();
    }

    public record RejectRequest(String reason) {
    }
}
