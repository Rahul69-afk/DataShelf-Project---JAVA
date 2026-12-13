package com.datashelf.service;

import java.util.Locale;
import java.util.regex.Pattern;

import com.datashelf.config.Db;
import com.datashelf.dao.UserDao;
import com.datashelf.exception.ConflictException;
import com.datashelf.exception.UnauthorizedException;
import com.datashelf.exception.ValidationException;
import com.datashelf.model.User;
import org.mindrot.jbcrypt.BCrypt;
import org.springframework.stereotype.Service;

/**
 * Registration and login.
 *
 * <p>Passwords are stored only as BCrypt hashes (cost 10). BCrypt salts every hash and is
 * intentionally slow, so a stolen database file cannot be turned into usable passwords with a
 * fast brute-force attack.</p>
 */
@Service
public class AuthService {

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_]{3,40}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private final Db db;
    private final UserDao userDao;

    public AuthService(Db db, UserDao userDao) {
        this.db = db;
        this.userDao = userDao;
    }

    public User register(String usernameRaw, String emailRaw, String password) {
        String username = usernameRaw == null ? "" : usernameRaw.trim();
        String email = emailRaw == null ? "" : emailRaw.trim().toLowerCase(Locale.ROOT);

        if (!USERNAME.matcher(username).matches()) {
            throw new ValidationException(
                    "Username must be 3-40 characters and may only contain letters, digits and '_'.");
        }
        if (!EMAIL.matcher(email).matches()) {
            throw new ValidationException("Please enter a valid email address.");
        }
        if (password == null || password.length() < 8) {
            throw new ValidationException("Password must be at least 8 characters long.");
        }
        if (password.length() > 72) {
            throw new ValidationException("Password must be at most 72 characters long.");
        }

        return db.inTransaction(connection -> {
            if (userDao.existsByUsernameOrEmail(connection, username, email)) {
                throw new ConflictException("That username or email address is already registered.");
            }
            String hash = BCrypt.hashpw(password, BCrypt.gensalt(10));
            long id = userDao.insert(connection, username, email, hash, "MEMBER");
            return userDao.findById(connection, id)
                    .orElseThrow(() -> new IllegalStateException("User disappeared after insert"));
        });
    }

    /** Login accepts the username or the email address. */
    public User login(String loginRaw, String password) {
        if (loginRaw == null || loginRaw.isBlank() || password == null) {
            throw new ValidationException("Username/email and password are required.");
        }
        String login = loginRaw.trim();
        User user = db.read(connection -> userDao.findByUsernameOrEmail(connection, login))
                .orElseThrow(() -> new UnauthorizedException("Invalid username/email or password."));

        if (!BCrypt.checkpw(password, user.passwordHash())) {
            throw new UnauthorizedException("Invalid username/email or password.");
        }
        return user;
    }

    public User requireById(long id) {
        return db.read(connection -> userDao.findById(connection, id))
                .orElseThrow(() -> new UnauthorizedException("Your session is no longer valid."));
    }

    public User byId(long id) {
        return db.read(connection -> userDao.findById(connection, id))
                .orElseThrow(() -> new UnauthorizedException("Your session is no longer valid."));
    }

    /** Only used by the sample-data loader to know whether the database is empty. */
    public long userCount() {
        return db.read(userDao::count);
    }
}
