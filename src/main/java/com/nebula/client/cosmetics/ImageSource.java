package com.nebula.client.cosmetics;

/**
 * Where a texture's bytes come from, which is one https address the API named.
 *
 * <p>It is an interface so the texture cache never reaches the HTTP client
 * itself: an image is either on this disk already or fetched from the address
 * the answer named, and nothing else is a source.</p>
 */
interface ImageSource {

    byte[] image(String url) throws CosmeticsException;
}
