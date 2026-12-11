package com.meditrace.testsupport;

import com.meditrace.model.Batch;
import com.meditrace.model.Role;
import com.meditrace.model.User;
import com.meditrace.model.UserFactory;
import com.meditrace.util.SignatureUtil;

import java.math.BigDecimal;
import java.security.KeyPair;
import java.time.LocalDate;

/**
 * Small factory methods for domain objects used across the tests (Indian demo values).
 */
public final class TestData {

    private TestData() {
        // no instances
    }

    /** One RSA key pair shared by all test users (key generation is slow). */
    public static final KeyPair KEYS = SignatureUtil.generateKeyPair();
    /** {@link #KEYS}' public key as stored in users.public_key. */
    public static final String PUBLIC_KEY = SignatureUtil.encodePublicKey(KEYS.getPublic());
    /** Password that unlocks {@link #PRIVATE_KEY_ENC}. */
    public static final String KEY_PASSWORD = "demo1234";
    /** {@link #KEYS}' private key encrypted with {@link #KEY_PASSWORD}. */
    public static final String PRIVATE_KEY_ENC = SignatureUtil.encryptPrivateKey(KEYS.getPrivate(), KEY_PASSWORD);

    /**
     * A user of the given role with an id and the usual profile fields filled in.
     *
     * @param role     the role
     * @param id       the user id
     * @param username login name
     * @return a Manufacturer, Distributor or Pharmacy
     */
    public static User user(Role role, long id, String username) {
        User u = UserFactory.create(role);
        u.setUserId(id);
        u.setUsername(username);
        u.setEmail(username + "@example.in");
        u.setPasswordHash("unused");
        // Every test user can sign records (one shared key pair keeps the tests fast).
        u.setPublicKey(PUBLIC_KEY);
        u.setPrivateKeyEnc(PRIVATE_KEY_ENC);
        u.setSigningKey(KEYS.getPrivate());
        u.setFullName("Test " + username);
        u.setCompany(switch (role) {
            case MANUFACTURER -> "XYZ Pharma Pvt. Ltd.";
            case DISTRIBUTOR -> "ABC Distributors";
            case PHARMACY -> "Sharma Medicals";
        });
        u.setCity(switch (role) {
            case MANUFACTURER -> "Baddi";
            case DISTRIBUTOR -> "Delhi";
            case PHARMACY -> "Ghaziabad";
        });
        return u;
    }

    /** @return manufacturer xyzpharma with id 1 */
    public static User manufacturer() {
        return user(Role.MANUFACTURER, 1, "xyzpharma");
    }

    /** @return distributor abcdist with id 2 */
    public static User distributor() {
        return user(Role.DISTRIBUTOR, 2, "abcdist");
    }

    /** @return pharmacy sharmamed with id 3 */
    public static User pharmacy() {
        return user(Role.PHARMACY, 3, "sharmamed");
    }

    /**
     * A valid, unsaved Paracetamol batch.
     *
     * @param batchNo  batch number
     * @param packs    number of packs
     * @return the batch
     */
    public static Batch batch(String batchNo, int packs) {
        Batch b = new Batch();
        b.setBatchNo(batchNo);
        b.setMedicineName("Paracetamol");
        b.setStrength("500 mg");
        b.setDosageForm("Tablet");
        b.setMfgDate(LocalDate.now().minusMonths(1));
        b.setExpiryDate(LocalDate.now().plusYears(2));
        b.setMrp(new BigDecimal("25.00"));
        b.setPackCount(packs);
        return b;
    }
}
