package com.nebula.client.cosmetics

/**
 * One refusal of the cosmetics API, or the reason it could not be reached.
 *
 * An answer the API refuses carries its status and, for a 429, the wait the
 * answer names (`retryAfter`, §6.6 of the contract): the manager paces the
 * next batch by that value instead of guessing, so a refused batch is not
 * repeated into the same window. A message never carries a token — this mod
 * holds none (§7).
 */
class CosmeticsException(
    message: String,
    private val code: Int,
    private val retry: Long,
    cause: Throwable?,
) : Exception(message, cause) {

    /** The status of the answer, or 0 when no answer arrived at all. */
    fun status(): Int = code

    /** How long the API asked the caller to wait, or 0 when it asked for nothing. */
    fun retryAfterMs(): Long = retry

    /** True when the API refused this address's window and named a wait. */
    fun rateLimited(): Boolean = code == 429
}
