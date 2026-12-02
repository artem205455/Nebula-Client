package com.nebula.client.net;

/**
 * One HTTP answer: its status and its body.
 *
 * <p>It is what {@link Network} hands back for every request, so the caller
 * never touches a socket, a stream or a connection: the cosmetics code reads a
 * status and a body, and the route that produced them is the network layer's
 * business.</p>
 */
public final class Answer {

    private final int status;
    private final byte[] body;

    public Answer(int status, byte[] body) {
        this.status = status;
        this.body = body == null ? new byte[0] : body;
    }

    /** The HTTP status. */
    public int status() {
        return status;
    }

    /** The body, never null and never larger than the cap it was read with. */
    public byte[] body() {
        return body;
    }
}
