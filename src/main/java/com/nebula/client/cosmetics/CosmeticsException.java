package com.nebula.client.cosmetics;

/**
 * One refusal of the cosmetics API, or the reason it could not be reached.
 *
 * <p>An answer the API refuses carries its status and, for a 429, the wait the
 * answer names ({@code retryAfter}, §6.6 of the contract): the manager paces
 * the next batch by that value instead of guessing, so a refused batch is not
 * repeated into the same window. A message never carries a token — this mod
 * holds none (§7).</p>
 */
public final class CosmeticsException extends Exception {

    private final int status;
    private final long retryAfterMs;

    public CosmeticsException(String message, int status, long retryAfterMs, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.retryAfterMs = retryAfterMs;
    }

    /** The status of the answer, or 0 when no answer arrived at all. */
    public int status() {
        return status;
    }

    /** How long the API asked the caller to wait, or 0 when it asked for nothing. */
    public long retryAfterMs() {
        return retryAfterMs;
    }

    /** True when the API refused this address's window and named a wait. */
    public boolean rateLimited() {
        return status == 429;
    }
}
