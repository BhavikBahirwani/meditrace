package com.meditrace.dao;

import com.meditrace.exception.DataAccessException;
import com.meditrace.model.Role;
import com.meditrace.model.User;
import com.meditrace.model.UserFactory;
import com.meditrace.util.ConnectionProvider;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * JDBC access to the {@code users} table.
 * Rows are turned into the right subclass (Manufacturer / Distributor / Pharmacy) by
 * {@link UserFactory}.
 */
public class UserDAO extends AbstractDAO implements GenericDAO<User, Long> {

    /** Creates a DAO that uses the application's MySQL database. */
    public UserDAO() {
        super();
    }

    /**
     * Creates a DAO on a specific connection source.
     *
     * @param connections where to get JDBC connections (H2 in tests)
     */
    public UserDAO(ConnectionProvider connections) {
        super(connections);
    }

    private static final String COLUMNS =
            "user_id, username, email, password_hash, full_name, role, company, city, license_no, created_at, "
                    + "public_key, private_key_enc";

    /** Maps one row to a User subclass chosen by the role column. */
    private static final RowMapper<User> MAPPER = rs -> {
        User u = UserFactory.create(Role.valueOf(rs.getString("role")));
        u.setUserId(rs.getLong("user_id"));
        u.setUsername(rs.getString("username"));
        u.setEmail(rs.getString("email"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setFullName(rs.getString("full_name"));
        u.setCompany(rs.getString("company"));
        u.setCity(rs.getString("city"));
        u.setLicenseNo(rs.getString("license_no"));
        u.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        u.setPublicKey(rs.getString("public_key"));
        u.setPrivateKeyEnc(rs.getString("private_key_enc"));
        return u;
    };

    @Override
    public Optional<User> findById(Long id) throws DataAccessException {
        return queryOne("SELECT " + COLUMNS + " FROM users WHERE user_id = ?", MAPPER, id);
    }

    @Override
    public List<User> findAll() throws DataAccessException {
        return queryList("SELECT " + COLUMNS + " FROM users ORDER BY role, company", MAPPER);
    }

    @Override
    public Long save(User u) throws DataAccessException {
        long id = insertAndGetKey(
                "INSERT INTO users (username, email, password_hash, full_name, role, company, city, license_no, "
                        + "public_key, private_key_enc) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                u.getUsername(), u.getEmail(), u.getPasswordHash(), u.getFullName(),
                u.getRole(), u.getCompany(), u.getCity(), u.getLicenseNo(), u.getPublicKey(), u.getPrivateKeyEnc());
        u.setUserId(id);
        return id;
    }

    /** Profile update (password and role are not changed here). */
    @Override
    public boolean update(User u) throws DataAccessException {
        return executeUpdate(
                "UPDATE users SET email = ?, full_name = ?, company = ?, city = ?, license_no = ? WHERE user_id = ?",
                u.getEmail(), u.getFullName(), u.getCompany(), u.getCity(), u.getLicenseNo(), u.getUserId()) == 1;
    }

    @Override
    public long count() throws DataAccessException {
        return queryLong("SELECT COUNT(*) FROM users");
    }

    /**
     * Stores a key pair for an account that has none yet (accounts created before signatures
     * get theirs at their next login). Never replaces an existing key, because older blocks
     * were signed with it.
     *
     * @param u the user, with public key and encrypted private key set
     * @return true if the keys were stored
     * @throws DataAccessException on SQL errors
     */
    public boolean saveKeysIfMissing(User u) throws DataAccessException {
        return executeUpdate("UPDATE users SET public_key = ?, private_key_enc = ? "
                + "WHERE user_id = ? AND public_key IS NULL", u.getPublicKey(), u.getPrivateKeyEnc(), u.getUserId()) == 1;
    }

    // ---------------------------------------------------------------- extra finders

    /**
     * Finds an account by its login name.
     *
     * @param username the login name
     * @return the user (as its concrete subclass), or empty
     * @throws DataAccessException on SQL errors
     */
    public Optional<User> findByUsername(String username) throws DataAccessException {
        return queryOne("SELECT " + COLUMNS + " FROM users WHERE username = ?", MAPPER, username);
    }

    /**
     * All accounts of one role, e.g. the distributors a manufacturer can ship to.
     *
     * @param role the role
     * @return users ordered by company
     * @throws DataAccessException on SQL errors
     */
    public List<User> findByRole(Role role) throws DataAccessException {
        return queryList("SELECT " + COLUMNS + " FROM users WHERE role = ? ORDER BY company, city", MAPPER, role);
    }

    /**
     * Checks whether a login name is taken.
     *
     * @param username the login name
     * @return true if an account uses it
     * @throws DataAccessException on SQL errors
     */
    public boolean existsByUsername(String username) throws DataAccessException {
        return queryLong("SELECT COUNT(*) FROM users WHERE username = ?", username) > 0;
    }

    /**
     * Checks whether an email address is already registered.
     *
     * @param email the address
     * @return true if an account uses it
     * @throws DataAccessException on SQL errors
     */
    public boolean existsByEmail(String email) throws DataAccessException {
        return queryLong("SELECT COUNT(*) FROM users WHERE email = ?", email) > 0;
    }

    /**
     * Number of participants per role. {@link EnumMap} is the natural Map for enum keys:
     * compact, ordered by declaration and faster than a HashMap.
     */
    public Map<Role, Long> countByRole() throws DataAccessException {
        Map<Role, Long> counts = new EnumMap<>(Role.class);
        for (Role r : Role.values()) {
            counts.put(r, 0L);
        }
        queryList("SELECT role, COUNT(*) AS n FROM users GROUP BY role",
                rs -> counts.put(Role.valueOf(rs.getString("role")), rs.getLong("n")));
        return counts;
    }
}
