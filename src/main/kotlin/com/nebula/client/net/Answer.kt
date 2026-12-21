package com.nebula.client.net

/**
 * One HTTP answer: its status and its body.
 *
 * It is what [Network] hands back for every request, so the caller never
 * touches a socket, a stream or a connection: the cosmetics code reads a
 * status and a body, and the route that produced them is the network layer's
 * business.
 */
class Answer(status: Int, body: ByteArray?) {

    private val code: Int = status
    private val data: ByteArray = body ?: ByteArray(0)

    /** The HTTP status. */
    fun status(): Int = code

    /** The body, never null and never larger than the cap it was read with. */
    fun body(): ByteArray = data
}
