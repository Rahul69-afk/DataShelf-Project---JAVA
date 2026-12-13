package com.datashelf.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import com.datashelf.model.User;
import com.datashelf.service.ReviewService;
import com.datashelf.util.Views;
import com.datashelf.web.SessionAuth;
import org.springframework.http.HttpStatus;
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

/** GET/POST/PUT/DELETE reviews for one dataset. */
@RestController
@RequestMapping("/api/datasets/{id}/reviews")
public class ReviewController {

    private final ReviewService reviewService;
    private final SessionAuth sessionAuth;

    public ReviewController(ReviewService reviewService, SessionAuth sessionAuth) {
        this.reviewService = reviewService;
        this.sessionAuth = sessionAuth;
    }

    @GetMapping
    public Map<String, Object> list(@PathVariable long id,
                                     @RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "10") int size,
                                     HttpServletRequest request) {
        User viewer = sessionAuth.current(request);
        Map<String, Object> json = new LinkedHashMap<>(
                Views.page(reviewService.list(id, page, size), Views::review));
        if (viewer != null) {
            json.put("myReview", reviewService.myReview(id, viewer)
                    .map(Views::review).orElse(null));
            json.put("canReview", json.get("myReview") == null);
        } else {
            json.put("myReview", null);
            json.put("canReview", false);
        }
        return json;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> add(@PathVariable long id,
                                                    @RequestBody ReviewRequest body,
                                                    HttpServletRequest request) {
        User user = sessionAuth.requireUser(request);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("message", "Thanks for rating this dataset.");
        json.put("review", Views.review(reviewService.add(id, user, body.rating(), body.review())));
        return ResponseEntity.status(HttpStatus.CREATED).body(json);
    }

    @PutMapping
    public Map<String, Object> update(@PathVariable long id, @RequestBody ReviewRequest body,
                                       HttpServletRequest request) {
        User user = sessionAuth.requireUser(request);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("message", "Review updated.");
        json.put("review", Views.review(reviewService.update(id, user, body.rating(),
                body.review())));
        return json;
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(@PathVariable long id, HttpServletRequest request) {
        User user = sessionAuth.requireUser(request);
        reviewService.delete(id, user);
        return ResponseEntity.noContent().build();
    }

    public record ReviewRequest(Integer rating, String review) {
    }
}
