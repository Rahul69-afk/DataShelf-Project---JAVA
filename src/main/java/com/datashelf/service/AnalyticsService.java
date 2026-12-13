package com.datashelf.service;

import java.util.LinkedHashMap;
import java.util.Map;

import com.datashelf.config.Db;
import com.datashelf.dao.AnalyticsDao;
import org.springframework.stereotype.Service;

/** Platform analytics (admin). Every series is aggregated by MySQL, not in Java. */
@Service
public class AnalyticsService {

    private final Db db;
    private final AnalyticsDao analyticsDao;

    public AnalyticsService(Db db, AnalyticsDao analyticsDao) {
        this.db = db;
        this.analyticsDao = analyticsDao;
    }

    public Map<String, Object> dashboard() {
        return db.read(connection -> {
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("overview", analyticsDao.overview(connection));
            json.put("uploadsPerWeek", analyticsDao.uploadsPerWeek(connection));
            json.put("downloadsPerCategory", analyticsDao.downloadsPerCategory(connection));
            json.put("topDatasets", analyticsDao.topDatasets(connection, 10));
            json.put("qualityByCategory", analyticsDao.qualityByCategory(connection));
            json.put("contributors", analyticsDao.contributors(connection, 10));
            return json;
        });
    }
}
