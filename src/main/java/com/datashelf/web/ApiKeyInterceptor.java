package com.datashelf.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.datashelf.service.ApiKeyContext;
import com.datashelf.service.ApiKeyService;
import com.datashelf.service.RateLimiter;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Guards every /api/v1/** endpoint.
 *
 * <ol>
 *   <li>read the X-API-Key header       -> 401 when missing or unknown;</li>
 *   <li>apply the 60 requests/minute window -> 429 when exceeded;</li>
 *   <li>expose the key owner to the controller as a request attribute.</li>
 * </ol>
 */
@Component
public class ApiKeyInterceptor implements HandlerInterceptor {

    public static final String ATTRIBUTE = "datashelf.apiKeyContext";

    private final ApiKeyService apiKeyService;
    private final RateLimiter rateLimiter;

    public ApiKeyInterceptor(ApiKeyService apiKeyService, RateLimiter rateLimiter) {
        this.apiKeyService = apiKeyService;
        this.rateLimiter = rateLimiter;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        ApiKeyContext context = apiKeyService.authenticate(request.getHeader("X-API-Key"));
        rateLimiter.check(context.key().id());
        request.setAttribute(ATTRIBUTE, context);
        return true;
    }
}
