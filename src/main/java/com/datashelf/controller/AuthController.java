package com.datashelf.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import com.datashelf.model.ApiKey;
import com.datashelf.model.Page;
import com.datashelf.model.User;
import com.datashelf.service.ApiKeyService;
import com.datashelf.service.AuthService;
import com.datashelf.service.DatasetService;
import com.datashelf.util.Views;
import com.datashelf.web.SessionAuth;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Login, registration and the "my account" endpoints used by the web UI. */
@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService authService;
    private final SessionAuth sessionAuth;
    private final ApiKeyService apiKeyService;
    private final DatasetService datasetService;

    public AuthController(AuthService authService, SessionAuth sessionAuth,
                          ApiKeyService apiKeyService, DatasetService datasetService) {
        this.authService = authService;
        this.sessionAuth = sessionAuth;
        this.apiKeyService = apiKeyService;
        this.datasetService = datasetService;
    }

    @PostMapping("/auth/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody RegisterRequest body,
                                                         HttpServletRequest request) {
        User user = authService.register(body.username(), body.email(), body.password());
        sessionAuth.login(request, user);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("message", "Welcome to DataShelf, " + user.username() + "!");
        json.put("user", Views.user(user));
        return ResponseEntity.status(HttpStatus.CREATED).body(json);
    }

    @PostMapping("/auth/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody LoginRequest body,
                                                      HttpServletRequest request) {
        User user = authService.login(body.usernameOrEmail(), body.password());
        sessionAuth.login(request, user);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("message", "Logged in as " + user.username());
        json.put("user", Views.user(user));
        return ResponseEntity.ok(json);
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        sessionAuth.logout(request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/auth/me")
    public Map<String, Object> me(HttpServletRequest request) {
        User user = sessionAuth.current(request);
        if (user == null) {
            return Map.of("user", Map.of());
        }
        return Map.of("user", Views.user(user));
    }

    /** Returns the caller's key or 404 when none was generated yet. */
    @GetMapping("/me/api-key")
    public Map<String, Object> myApiKey(HttpServletRequest request) {
        User user = sessionAuth.requireUser(request);
        ApiKey key = apiKeyService.forUser(user.id());
        return Map.of("apiKey", Views.apiKey(key));
    }

    /** Creates the first key, or regenerates it (the old key stops working immediately). */
    @PostMapping("/me/api-key")
    public Map<String, Object> generateApiKey(HttpServletRequest request) {
        User user = sessionAuth.requireUser(request);
        ApiKey key = apiKeyService.generate(user.id());
        return Map.of("message", "API key generated. Store it somewhere safe.", "apiKey",
                Views.apiKey(key));
    }

    @GetMapping("/me/datasets")
    public Map<String, Object> myDatasets(@RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "10") int size,
                                           HttpServletRequest request) {
        User user = sessionAuth.requireUser(request);
        Page<com.datashelf.model.Dataset> datasets = datasetService.byOwner(user.id(), page, size);
        return Views.page(datasets, Views::datasetSummary);
    }

    @GetMapping("/me/downloads")
    public Map<String, Object> myDownloads(@RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "20") int size,
                                            HttpServletRequest request) {
        User user = sessionAuth.requireUser(request);
        return Views.page(datasetService.downloadsByUser(user, page, size), Views::download);
    }

    @GetMapping("/me/stats")
    public Map<String, Object> myStats(HttpServletRequest request) {
        User user = sessionAuth.requireUser(request);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("stats", datasetService.ownerStats(user.id()));
        json.put("downloadsOverTime", datasetService.downloadsOverTime(user.id()));
        return json;
    }

    public record RegisterRequest(String username, String email, String password) {
    }

    public record LoginRequest(String usernameOrEmail, String password) {
    }
}
