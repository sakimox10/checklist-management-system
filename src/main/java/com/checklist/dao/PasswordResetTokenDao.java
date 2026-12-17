package com.checklist.dao;

import java.util.List;

/**
 * Password reset tokens. Only the SHA-256 hash of a token is stored, never the token itself.
 * Expiry uses the database clock (NOW()) on both write and check, so app and DB time zones cannot disagree.
 */
public class PasswordResetTokenDao {

    public static class TokenRow {
        public long id;
        public long userId;
    }

    /** Marks every unused token of the user as used, so only the newest link works. */
    public int invalidateOpen(long userId) {
        return JdbcHelper.update("UPDATE password_reset_tokens SET used_at = NOW() WHERE user_id = ? AND used_at IS NULL", userId);
    }

    public long create(long userId, String tokenHash, int minutes) {
        return JdbcHelper.insert("INSERT INTO password_reset_tokens (user_id, token_hash, expires_at) VALUES (?, ?, NOW() + INTERVAL ? MINUTE)",
                userId, tokenHash, minutes);
    }

    /** Number of links requested for this user in the last N minutes (simple abuse limit). */
    public int recentCount(long userId, int minutes) {
        return JdbcHelper.count("SELECT COUNT(*) FROM password_reset_tokens WHERE user_id = ? AND created_at > NOW() - INTERVAL ? MINUTE", userId, minutes);
    }

    /** A token that exists, is unused and has not expired. */
    public TokenRow findValid(String tokenHash) {
        List<TokenRow> rows = JdbcHelper.list("SELECT id, user_id FROM password_reset_tokens WHERE token_hash = ? AND used_at IS NULL AND expires_at > NOW()",
                rs -> { TokenRow t = new TokenRow(); t.id = rs.getLong("id"); t.userId = rs.getLong("user_id"); return t; }, tokenHash);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Uses the token once. Returns false if another request used it first or it expired meanwhile. */
    public boolean consume(long tokenId) {
        return JdbcHelper.update("UPDATE password_reset_tokens SET used_at = NOW() WHERE id = ? AND used_at IS NULL AND expires_at > NOW()", tokenId) == 1;
    }
}
