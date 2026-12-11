package com.meditrace.service;

import com.meditrace.exception.MediTraceException;
import com.meditrace.model.Transaction;
import com.meditrace.model.User;
import com.meditrace.util.SignatureUtil;

/**
 * Signs a supply-chain record with the acting user's private key, inside the same JDBC
 * transaction that writes it. The signed text is {@link SignatureUtil#message} over the record's
 * fingerprint ({@code txHash}) and the fingerprint of what it covers (the batch for a
 * registration, the list of packs for a handover): exactly the values that are later sealed in
 * the block, so anyone can re-check the signature from the block and the user's public key.
 */
final class RecordSigner {

    /** Shown when the user's key is not unlocked (e.g. the session survived a server restart). */
    static final String KEY_LOCKED = "Your digital signing key is not unlocked. Please sign out and sign "
            + "in again, then repeat this action.";

    private RecordSigner() {
    }

    /**
     * Fails early, before anything is written, if the user cannot sign.
     *
     * @param user the acting user
     * @throws MediTraceException if no private key is unlocked for this session
     */
    static void requireKey(User user) throws MediTraceException {
        if (user.getSigningKey() == null) {
            throw new MediTraceException(KEY_LOCKED);
        }
    }

    /**
     * Signs one record.
     *
     * @param user        the acting user (sender of a handover, manufacturer of a batch)
     * @param tx          the record, already inserted (its id is part of the fingerprint)
     * @param contentHash batch or pack-list fingerprint
     * @return the Base64 signature
     * @throws MediTraceException if the key is not unlocked
     */
    static String sign(User user, Transaction tx, String contentHash) throws MediTraceException {
        requireKey(user);
        return SignatureUtil.sign(user.getSigningKey(), SignatureUtil.message(tx.computeHash(), contentHash));
    }
}
