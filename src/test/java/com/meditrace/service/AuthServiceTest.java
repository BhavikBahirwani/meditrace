package com.meditrace.service;

import com.meditrace.dao.UserDAO;
import com.meditrace.exception.AuthenticationException;
import com.meditrace.model.Pharmacy;
import com.meditrace.model.Role;
import com.meditrace.model.User;
import com.meditrace.testsupport.TestData;
import com.meditrace.util.PasswordUtil;
import com.meditrace.util.SignatureUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link AuthService} with a mocked {@link UserDAO}: login success and
 * failure, the brute-force lock, and every registration rule.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceTest {

    /** The lock-out counters are shared, so every test uses its own username. */
    private static final AtomicInteger SEQ = new AtomicInteger();
    private static String demoHash;

    @Mock
    private UserDAO userDAO;
    private AuthService service;

    @BeforeAll
    static void hashOnce() {
        demoHash = PasswordUtil.hash("demo1234");   // PBKDF2 is slow on purpose; hash once
    }

    @BeforeEach
    void setUp() {
        service = new AuthService(userDAO);
    }

    private User account(String username) throws Exception {
        User u = TestData.user(Role.PHARMACY, 3, username);
        u.setPasswordHash(demoHash);
        when(userDAO.findByUsername(username)).thenReturn(Optional.of(u));
        return u;
    }

    private static String uniqueName() {
        return "user" + SEQ.incrementAndGet();
    }

    @Test
    @DisplayName("correct password returns the user as its concrete subclass")
    void loginSuccess() throws Exception {
        String name = uniqueName();
        account(name);
        User u = service.login("  " + name + " ", "demo1234");
        assertInstanceOf(Pharmacy.class, u);
    }

    @Test
    @DisplayName("wrong password and unknown user give the same message")
    void loginFailureMessagesMatch() throws Exception {
        String name = uniqueName();
        account(name);
        AuthenticationException wrong = assertThrows(AuthenticationException.class,
                () -> service.login(name, "wrong-pass"));
        when(userDAO.findByUsername("ghost")).thenReturn(Optional.empty());
        AuthenticationException unknown = assertThrows(AuthenticationException.class,
                () -> service.login("ghost", "demo1234"));
        assertEquals(wrong.getMessage(), unknown.getMessage());
    }

    @Test
    @DisplayName("blank fields are rejected without a database lookup")
    void blankLogin() throws Exception {
        assertThrows(AuthenticationException.class, () -> service.login(" ", "x"));
        assertThrows(AuthenticationException.class, () -> service.login("a", null));
        verify(userDAO, never()).findByUsername(anyString());
    }

    @Test
    @DisplayName("five wrong passwords lock the account, even for the right password")
    void lockout() throws Exception {
        String name = uniqueName();
        account(name);
        for (int i = 0; i < 5; i++) {
            assertThrows(AuthenticationException.class, () -> service.login(name, "nope-nope"));
        }
        AuthenticationException locked = assertThrows(AuthenticationException.class,
                () -> service.login(name, "demo1234"));
        assertTrue(locked.getMessage().startsWith("Too many failed attempts"));
        verify(userDAO, times(5)).findByUsername(name);
    }

    @Test
    @DisplayName("a valid registration saves a hashed password and the chosen role")
    void registerSuccess() throws Exception {
        User u = service.register("newchemist", "new@chemist.in", "s3cret-pass", "s3cret-pass",
                " Ravi Mehta ", "pharmacy", "Mehta Medicos", "Noida", " UP-NOI-1 ");
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userDAO).save(saved.capture());
        assertEquals(Role.PHARMACY, saved.getValue().getRole());
        assertEquals("Ravi Mehta", u.getFullName());
        assertEquals("UP-NOI-1", u.getLicenseNo());
        assertNotEquals("s3cret-pass", u.getPasswordHash());
        assertTrue(PasswordUtil.verify("s3cret-pass", u.getPasswordHash()));
        // a fresh RSA key pair: public key stored, private key stored only encrypted with the password
        assertNotNull(saved.getValue().getPublicKey());
        assertNotNull(SignatureUtil.decodePublicKey(u.getPublicKey()));
        assertEquals(u.getSigningKey(), SignatureUtil.decryptPrivateKey(u.getPrivateKeyEnc(), "s3cret-pass"));
        assertNull(SignatureUtil.decryptPrivateKey(u.getPrivateKeyEnc(), "wrong-pass"));
    }

    @Test
    @DisplayName("each registration rule stops the first invalid field")
    void registerValidation() throws Exception {
        assertRejected("ok_name", "a@b.in", "password1", "password1", "N", "chemist", "C", "City", "role");
        assertRejected("x", "a@b.in", "password1", "password1", "N", "PHARMACY", "C", "City", "Username");
        assertRejected("ok_name", "not-an-email", "password1", "password1", "N", "PHARMACY", "C", "City", "email");
        assertRejected("ok_name", "a@b.in", "short", "short", "N", "PHARMACY", "C", "City", "at least");
        assertRejected("ok_name", "a@b.in", "password1", "password2", "N", "PHARMACY", "C", "City", "match");
        assertRejected("ok_name", "a@b.in", "password1", "password1", "N", "PHARMACY", " ", "City", "required");
        verify(userDAO, never()).save(any());
    }

    @Test
    @DisplayName("taken usernames and emails are rejected")
    void registerDuplicates() throws Exception {
        when(userDAO.existsByUsername("taken")).thenReturn(true);
        assertRejected("taken", "a@b.in", "password1", "password1", "N", "PHARMACY", "C", "City", "taken");
        when(userDAO.existsByEmail("used@b.in")).thenReturn(true);
        assertRejected("free", "used@b.in", "password1", "password1", "N", "PHARMACY", "C", "City", "email");
        verify(userDAO, never()).save(any());
    }

    private void assertRejected(String username, String email, String password, String confirm, String name,
                                String role, String company, String city, String messagePart) {
        AuthenticationException e = assertThrows(AuthenticationException.class,
                () -> service.register(username, email, password, confirm, name, role, company, city, null));
        assertTrue(e.getMessage().contains(messagePart), e.getMessage());
    }

    // ------------------------------------------------------------------ signing keys

    @Test
    @DisplayName("login unlocks the stored private key with the password")
    void loginUnlocksSigningKey() throws Exception {
        String name = uniqueName();
        User stored = account(name);
        stored.setSigningKey(null);                       // as loaded from the database
        User u = service.login(name, TestData.KEY_PASSWORD);
        assertEquals(TestData.KEYS.getPrivate(), u.getSigningKey());
        verify(userDAO, never()).saveKeysIfMissing(any());
    }

    @Test
    @DisplayName("an account from before signatures gets a key pair at its next login")
    void legacyAccountGetsKeys() throws Exception {
        String name = uniqueName();
        User stored = account(name);
        stored.setPublicKey(null);
        stored.setPrivateKeyEnc(null);
        stored.setSigningKey(null);
        when(userDAO.saveKeysIfMissing(stored)).thenReturn(true);

        User u = service.login(name, "demo1234");

        assertNotNull(u.getPublicKey());
        assertNotNull(u.getSigningKey());
        assertEquals(u.getSigningKey(), SignatureUtil.decryptPrivateKey(u.getPrivateKeyEnc(), "demo1234"));
    }

    @Test
    @DisplayName("a damaged stored key never blocks login, but leaves the key locked (and unchanged)")
    void damagedKeyStaysLocked() throws Exception {
        String name = uniqueName();
        User stored = account(name);
        stored.setPrivateKeyEnc("v1:broken:value:here");
        stored.setSigningKey(null);
        User u = service.login(name, "demo1234");
        assertNull(u.getSigningKey());
        assertEquals(TestData.PUBLIC_KEY, u.getPublicKey());
        verify(userDAO, never()).saveKeysIfMissing(any());
    }
}
