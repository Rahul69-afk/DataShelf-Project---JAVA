package com.datashelf.controller;

import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import com.datashelf.model.Category;
import com.datashelf.service.CategoryService;
import com.datashelf.service.TagService;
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

/** Categories (admin managed) and tags (created implicitly by uploads). */
@RestController
@RequestMapping("/api")
public class CatalogController {

    private final CategoryService categoryService;
    private final TagService tagService;
    private final SessionAuth sessionAuth;

    public CatalogController(CategoryService categoryService, TagService tagService,
                             SessionAuth sessionAuth) {
        this.categoryService = categoryService;
        this.tagService = tagService;
        this.sessionAuth = sessionAuth;
    }

    @GetMapping("/categories")
    public Map<String, Object> categories() {
        List<Map<String, Object>> content = categoryService.list().stream()
                .map(Views::category).toList();
        return Map.of("content", content, "total", content.size());
    }

    @PostMapping("/categories")
    public ResponseEntity<Map<String, Object>> createCategory(@RequestBody CategoryRequest body,
                                                               HttpServletRequest request) {
        sessionAuth.requireAdmin(request);
        Category category = categoryService.create(body.name(), body.description());
        return ResponseEntity.status(HttpStatus.CREATED).body(Views.category(category));
    }

    @PutMapping("/categories/{id}")
    public Map<String, Object> updateCategory(@PathVariable long id,
                                               @RequestBody CategoryRequest body,
                                               HttpServletRequest request) {
        sessionAuth.requireAdmin(request);
        categoryService.update(id, body.name(), body.description());
        return Map.of("message", "Category updated.");
    }

    @DeleteMapping("/categories/{id}")
    public ResponseEntity<Void> deleteCategory(@PathVariable long id, HttpServletRequest request) {
        sessionAuth.requireAdmin(request);
        categoryService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/tags")
    public Map<String, Object> tags() {
        List<Map<String, Object>> content = tagService.list().stream().map(Views::tag).toList();
        return Map.of("content", content, "total", content.size());
    }

    @GetMapping("/tags/suggest")
    public Map<String, Object> suggestTags(@RequestParam(required = false) String q) {
        return Map.of("suggestions", tagService.suggest(q));
    }

    public record CategoryRequest(String name, String description) {
    }
}
