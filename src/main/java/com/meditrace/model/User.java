package com.meditrace.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

/**
 * Abstract base class for every supply-chain participant (one row of the {@code users} table).
 *
 * <p><b>Abstraction:</b> a plain "User" never exists - every account is a
 * {@link Manufacturer}, {@link Distributor} or {@link Pharmacy}. Shared state (name,
 * company, city ...) lives here; role-specific behaviour is declared {@code abstract}
 * and supplied by each subclass.
 *
 * <p><b>Polymorphism:</b> code such as the verify page's journey timeline holds a
 * {@code User} reference and calls {@link #getJourneyLabel()} - the JVM picks the right
 * subclass method at runtime (dynamic dispatch).
 *
 * <p><b>Encapsulation:</b> fields are private and reached through getters/setters.
 * It is {@link Serializable} because it is stored in the HttpSession.
 */
public abstract class User implements Serializable {

    private static final long serialVersionUID = 1L;

    private long userId;
    private String username;
    private String email;
    /** PBKDF2 hash - never the plain password. Marked transient so it is never serialised with the session. */
    private transient String passwordHash;
    private String fullName;
    private String company;
    private String city;
    private String licenseNo;
    private LocalDateTime createdAt;

    // ---------------------------------------------------------------- abstract behaviour

    /** @return which kind of participant this is */
    public abstract Role getRole();

    /** Short description of what this participant does in the supply chain. */
    public abstract String getResponsibility();

    /** Label used for this participant's step on the customer's journey timeline. */
    public abstract String getJourneyLabel();

    // ---------------------------------------------------------------- overridable permissions

    /** Only manufacturers create batches; {@link Manufacturer} overrides this. */
    public boolean canRegisterBatch() {
        return false;
    }

    /** Only pharmacies sell to customers; {@link Pharmacy} overrides this. */
    public boolean canSellToCustomer() {
        return false;
    }

    /**
     * The role this participant ships stock to. Manufacturers ship to distributors and
     * distributors to pharmacies; a pharmacy sells to customers instead, so the default is
     * empty and the two subclasses override it (polymorphism instead of a role switch).
     *
     * @return the receiving role, or empty if this participant does not ship
     */
    public Optional<Role> getShipsToRole() {
        return Optional.empty();
    }

    /**
     * Whether this participant may hand stock over to an account of the given role.
     *
     * @param receiver role of the intended receiver
     * @return true if the handover follows the supply-chain order
     */
    public boolean canShipTo(Role receiver) {
        return receiver != null && getShipsToRole().filter(r -> r == receiver).isPresent();
    }

    // ---------------------------------------------------------------- concrete helpers

    /** e.g. "Sharma Medicals, Ghaziabad" */
    public String getDisplayName() {
        return company + ", " + city;
    }

    /** Returns the dashboard path. */
    public String getDashboardPath() {
        return getRole().getDashboardPath();
    }

    // ---------------------------------------------------------------- getters / setters

    /** Returns the user id. */
    public long getUserId() {
        return userId;
    }

    /**
     * Sets the user id.
     *
     * @param userId the new user id
     */
    public void setUserId(long userId) {
        this.userId = userId;
    }

    /** Returns the username. */
    public String getUsername() {
        return username;
    }

    /**
     * Sets the username.
     *
     * @param username the new username
     */
    public void setUsername(String username) {
        this.username = username;
    }

    /** Returns the email. */
    public String getEmail() {
        return email;
    }

    /**
     * Sets the email.
     *
     * @param email the new email
     */
    public void setEmail(String email) {
        this.email = email;
    }

    /** Returns the password hash. */
    public String getPasswordHash() {
        return passwordHash;
    }

    /**
     * Sets the password hash.
     *
     * @param passwordHash the new password hash
     */
    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    /** Returns the full name. */
    public String getFullName() {
        return fullName;
    }

    /**
     * Sets the full name.
     *
     * @param fullName the new full name
     */
    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    /** Returns the company. */
    public String getCompany() {
        return company;
    }

    /**
     * Sets the company.
     *
     * @param company the new company
     */
    public void setCompany(String company) {
        this.company = company;
    }

    /** Returns the city. */
    public String getCity() {
        return city;
    }

    /**
     * Sets the city.
     *
     * @param city the new city
     */
    public void setCity(String city) {
        this.city = city;
    }

    /** Returns the license no. */
    public String getLicenseNo() {
        return licenseNo;
    }

    /**
     * Sets the license no.
     *
     * @param licenseNo the new license no
     */
    public void setLicenseNo(String licenseNo) {
        this.licenseNo = licenseNo;
    }

    /** Returns the created at. */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * Sets the created at.
     *
     * @param createdAt the new created at
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    // ---------------------------------------------------------------- Object overrides

    /** Two User objects are equal when they represent the same database row. */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof User)) {
            return false;
        }
        User other = (User) o;
        return userId == other.userId && getRole() == other.getRole();
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, getRole());
    }

    @Override
    public String toString() {
        return getRole().getDisplayName() + "{" + username + ", " + getDisplayName() + "}";
    }
}
