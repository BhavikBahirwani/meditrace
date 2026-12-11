package com.meditrace.service;

import com.meditrace.dao.UserDAO;
import com.meditrace.exception.AuthenticationException;
import com.meditrace.exception.DataAccessException;
import com.meditrace.model.Role;
import com.meditrace.model.User;
import com.meditrace.model.UserFactory;
import com.meditrace.util.PasswordUtil;
import com.meditrace.util.SignatureUtil;
import com.meditrace.util.ValidationUtil;

import java.security.KeyPair;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Registration and login rules.
 *
 * <p>Includes a simple brute-force guard: after {@value #MAX_FAILURES} wrong passwords a
 * username is locked for 5 minutes. The counters live in a {@link ConcurrentHashMap}
 * because many servlet threads log in at the same time.
 */
public class AuthService {

    private static final Logger LOG = Logger.getLogger(AuthService.class.getName());

    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK_TIME = Duration.ofMinutes(5);

    /** Hash of a random password; checked when the username does not exist so timing looks the same. */
    private static final String DUMMY_HASH = PasswordUtil.hash("timing-equaliser-" + System.nanoTime());

    /** Shared across all AuthService instances: username -> failed attempts. */
    private static final Map<String, FailedAttempts> FAILURES = new ConcurrentHashMap<>();

    private final UserDAO userDAO;

    /** Production constructor: accounts are stored in MySQL. */
    public AuthService() {
        this(new UserDAO());
    }

    /**
     * Constructor used by unit tests to supply a mock DAO.
     *
     * @param userDAO access to the users table
     */
    public AuthService(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    /** Failure counter for one username (immutable; replaced atomically via Map.merge). */
    private record FailedAttempts(int count, Instant lastFailure) {
        boolean isLocked() {
            return count >= MAX_FAILURES && lastFailure.plus(LOCK_TIME).isAfter(Instant.now());
        }
    }

    /**
     * Checks username + password.
     *
     * @param username the account name typed on the login form
     * @param password the plain password typed on the login form
     * @return the logged-in user (as its concrete subclass)
     * @throws AuthenticationException with a message that is safe to show
     * @throws DataAccessException     if the database cannot be read
     */
    public User login(String username, String password) throws AuthenticationException, DataAccessException {
        if (ValidationUtil.isBlank(username) || ValidationUtil.isBlank(password)) {
            throw new AuthenticationException("Please enter your username and password.");
        }
        String key = username.trim().toLowerCase(Locale.ROOT);
        FailedAttempts attempts = FAILURES.get(key);
        if (attempts != null && attempts.isLocked()) {
            throw new AuthenticationException("Too many failed attempts. Please try again in a few minutes.");
        }

        Optional<User> found = userDAO.findByUsername(username.trim());
        String storedHash = found.map(User::getPasswordHash).orElse(DUMMY_HASH);
        boolean ok = PasswordUtil.verify(password, storedHash) && found.isPresent();

        if (!ok) {
            FAILURES.merge(key, new FailedAttempts(1, Instant.now()),
                    (old, one) -> new FailedAttempts(old.count() + 1, Instant.now()));
            // Same message for "no such user" and "wrong password" - do not reveal which usernames exist.
            throw new AuthenticationException("Incorrect username or password.");
        }
        FAILURES.remove(key);
        User user = found.get();
        unlockSigningKey(user, password);
        return user;
    }

    /**
     * Makes the user's private key usable for this session. The password just checked is the
     * only thing that can decrypt it. Accounts from before digital signatures get a key pair now.
     * A key that cannot be decrypted is never replaced (older blocks were signed with it): the
     * user can still sign in, but cannot sign new records until an administrator resets the key.
     */
    private void unlockSigningKey(User user, String password) throws DataAccessException {
        if (user.getPublicKey() == null) {
            assignNewKeys(user, password);
            if (!userDAO.saveKeysIfMissing(user)) {         // another login stored keys meanwhile
                user.setPublicKey(null);
                user.setPrivateKeyEnc(null);
                user.setSigningKey(null);
                LOG.warning("Signing keys of " + user.getUsername() + " were created by another login");
                return;
            }
            LOG.info("Generated a signing key pair for " + user.getUsername());
            return;
        }
        user.setSigningKey(SignatureUtil.decryptPrivateKey(user.getPrivateKeyEnc(), password));
        if (user.getSigningKey() == null) {
            LOG.warning("Could not unlock the signing key of " + user.getUsername());
        }
    }

    /** Creates a key pair, stores the private half encrypted with the password, and unlocks it. */
    private static void assignNewKeys(User user, String password) {
        KeyPair pair = SignatureUtil.generateKeyPair();
        user.setPublicKey(SignatureUtil.encodePublicKey(pair.getPublic()));
        user.setPrivateKeyEnc(SignatureUtil.encryptPrivateKey(pair.getPrivate(), password));
        user.setSigningKey(pair.getPrivate());
    }

    /**
     * Validates the form and creates a new account.
     *
     * @param username  login name (3-30 letters, digits, dots, dashes or underscores)
     * @param email     contact email, must be unique
     * @param password  plain password (hashed with PBKDF2 before storing)
     * @param confirm   the password typed a second time
     * @param fullName  the person's name
     * @param roleValue MANUFACTURER, DISTRIBUTOR or PHARMACY
     * @param company   company name
     * @param city      city of the business
     * @param licenseNo optional drug licence number
     * @return the saved user, with its generated id
     * @throws AuthenticationException describing the first invalid field
     * @throws DataAccessException     if the database cannot be written
     */
    public User register(String username, String email, String password, String confirm, String fullName,
                         String roleValue, String company, String city, String licenseNo)
            throws AuthenticationException, DataAccessException {

        final Role role = Role.parse(roleValue)
                .orElseThrow(() -> new AuthenticationException("Please choose your role in the supply chain."));
        if (!ValidationUtil.isValidUsername(username)) {
            throw new AuthenticationException("Username must be 3-30 letters, digits, dots, dashes or underscores.");
        }
        if (!ValidationUtil.isValidEmail(email)) {
            throw new AuthenticationException("Please enter a valid email address.");
        }
        if (!ValidationUtil.isValidPassword(password)) {
            throw new AuthenticationException("Password must be at least "
                    + ValidationUtil.MIN_PASSWORD_LENGTH + " characters.");
        }
        if (!password.equals(confirm)) {
            throw new AuthenticationException("The two passwords do not match.");
        }
        if (ValidationUtil.isBlank(fullName) || ValidationUtil.isBlank(company) || ValidationUtil.isBlank(city)) {
            throw new AuthenticationException("Name, company and city are required.");
        }
        if (userDAO.existsByUsername(username)) {
            throw new AuthenticationException("That username is already taken.");
        }
        if (userDAO.existsByEmail(email.trim())) {
            throw new AuthenticationException("An account with that email already exists.");
        }

        User user = UserFactory.create(role);
        user.setUsername(username.trim());
        user.setEmail(email.trim());
        user.setPasswordHash(PasswordUtil.hash(password));
        user.setFullName(ValidationUtil.truncate(fullName.trim(), 100));
        user.setCompany(ValidationUtil.truncate(company.trim(), 120));
        user.setCity(ValidationUtil.truncate(city.trim(), 60));
        user.setLicenseNo(ValidationUtil.truncate(ValidationUtil.clean(licenseNo), 40));
        assignNewKeys(user, password);                  // RSA key pair for signing records
        userDAO.save(user);
        return user;
    }
}
