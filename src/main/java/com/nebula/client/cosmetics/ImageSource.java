package com.nebula.client.cosmetics;

/**
 * Where a texture's bytes come from: one address the API named, and the digest
 * that address must answer with.
 *
 * <p>It is an interface so the texture cache never reaches the HTTP client
 * itself: an image is either on this disk already or fetched from the address
 * the answer named, and nothing else is a source. The digest is part of the
 * call because the bytes are checked against it before a decoder sees them.</p>
 */
interface ImageSource {

    byte[] image(String sha256, String url) throws CosmeticsException;
}
