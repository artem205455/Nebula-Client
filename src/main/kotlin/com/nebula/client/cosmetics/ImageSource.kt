package com.nebula.client.cosmetics

/**
 * Where a texture's bytes come from: one address the API named, and the digest
 * the answer named for it when the answer named one.
 *
 * It is an interface so the texture cache never reaches the HTTP client
 * itself: an image is either on this disk already or fetched from the address
 * the answer named, and nothing else is a source. The key is the name the
 * cache file has; `verified` says whether the answer named that bytes' digest,
 * which is what lets the bytes be checked before a decoder sees them.
 */
interface ImageSource {

    /**
     * One image. A verified image is checked against the key, which is its
     * digest; an unverified one is checked as a PNG and by its shape, because
     * the answer named an address and no digest.
     */
    @Throws(CosmeticsException::class)
    fun image(key: String, url: String, verified: Boolean): ByteArray
}
