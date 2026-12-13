package com.datashelf.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import com.datashelf.config.Db;
import com.datashelf.dao.UserDao;
import com.datashelf.exception.ForbiddenException;
import com.datashelf.exception.UnauthorizedException;
import com.datashelf.model.User;
import org.springframework.stereotype.Component;

/**
 * Session-based authentication for the web UI.
 *
 * <p>On a successful login the user id is stored in the HTTP session and the session id is
 * rotated ({@code changeSessionId()}), which prevents session fixation. The role is always
 * read from the database instead of from the session, so an admin cannot be forged in a
 * cookie.</p>
 */
@Component
public class SessionAuth {

    public static final String USER_ID = "datashelf.userId";

    private final Db db;
    private final UserDao userDao;

    public SessionAuth(Db db, UserDao userDao) {
        this.db = db;
        this.userDao = userDao;
    }

    /** The logged-in user, or null for anonymous visitors. */
    public User current(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(USER_ID);
        if (!(value instanceof Long userId)) {
            return null;
        }
        return db.read(connection -> userDao.findById(connection, userId)).orElse(null);
    }

    public User requireUser(HttpServletRequest request) {
        User user = current(request);
        if (user == null) {
            throw new UnauthorizedException("Please log in first.");
        }
        return user;
    }

    public User requireAdmin(HttpServletRequest request) {
        User user = requireUser(request);
        if (!"ADMIN".equals(user.role())) {
            throw new ForbiddenException("Only administrators can use this endpoint.");
        }
        return user;
    }

    public void login(HttpServletRequest request, User user) {
        HttpSession session = request.getSession(true);
        request.changeSessionId(); // rotate the id, so a known id cannot be reused (fixation)
        session.setAttribute(USER_ID, user.id());
    }

    public void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
