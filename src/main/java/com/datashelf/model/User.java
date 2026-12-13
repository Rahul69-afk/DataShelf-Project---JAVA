package com.datashelf.model;

import java.time.LocalDateTime;

/**
 * A platform account. MEMBER uploads, reviews and downloads; ADMIN additionally moderates.
 * passwordHash is BCrypt output and is never written to a JSON response.
 */
public record User(long id, String username, String email, String passwordHash, String role,
                   LocalDateTime createdAt) {
}
