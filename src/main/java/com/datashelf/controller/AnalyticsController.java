package com.datashelf.controller;

import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import com.datashelf.service.AnalyticsService;
import com.datashelf.web.SessionAuth;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Platform analytics for administrators. Every endpoint returns JSON that Chart.js can draw
 * directly: [{label, value}] series and tables of rows.
 */
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final SessionAuth sessionAuth;

    public AnalyticsController(AnalyticsService analyticsService, SessionAuth sessionAuth) {
        this.analyticsService = analyticsService;
        this.sessionAuth = sessionAuth;
    }

    @GetMapping
    public Map<String, Object> dashboard(HttpServletRequest request) {
        sessionAuth.requireAdmin(request);
        return analyticsService.dashboard();
    }

    @GetMapping("/uploads")
    public Map<String, Object> uploads(HttpServletRequest request) {
        sessionAuth.requireAdmin(request);
        return Map.of("series", analyticsService.dashboard().get("uploadsPerWeek"));
    }

    @GetMapping("/downloads")
    public Map<String, Object> downloads(HttpServletRequest request) {
        sessionAuth.requireAdmin(request);
        return Map.of("series", analyticsService.dashboard().get("downloadsPerCategory"));
    }

    @GetMapping("/top-datasets")
    public Map<String, Object> topDatasets(HttpServletRequest request) {
        sessionAuth.requireAdmin(request);
        return Map.of("datasets", analyticsService.dashboard().get("topDatasets"));
    }

    @GetMapping("/quality-by-category")
    public Map<String, Object> qualityByCategory(HttpServletRequest request) {
        sessionAuth.requireAdmin(request);
        return Map.of("series", analyticsService.dashboard().get("qualityByCategory"));
    }

    @GetMapping("/contributors")
    public Map<String, Object> contributors(HttpServletRequest request) {
        sessionAuth.requireAdmin(request);
        return Map.of("contributors", analyticsService.dashboard().get("contributors"));
    }
}
