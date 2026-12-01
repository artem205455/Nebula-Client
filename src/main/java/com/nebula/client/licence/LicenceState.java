package com.nebula.client.licence;

/**
 * What this build knows about the licence the launcher activated.
 *
 * <p>One of them is a licence the client verified itself: the signature, the
 * account, the device and the expiry, all from a ticket this build's own service
 * signed. The others are the ways a launch is not licensed, and each says which
 * one it is, so the window and the log never claim a check that did not
 * happen.</p>
 */
public enum LicenceState {

    /** A ticket this build verified, for this account, this device, and not expired. */
    ACTIVE("the licence is active for this account and this device"),

    /** The launcher has not activated a licence for this installation. */
    NOT_ACTIVATED("the launcher has not activated a licence"),

    /** A ticket that was valid and is not any more. */
    EXPIRED("the ticket has expired, so the next launch asks the service again"),

    /** A ticket this build's service did not sign for this account and device. */
    REFUSED("the ticket is not one this product issued for this account and device"),

    /** The launcher's file is not one this build can read. */
    UNREADABLE("the licence file could not be read"),

    /** A build without the licence's public key: it verifies nothing, and says so. */
    NO_KEY("this build carries no licence key, so no ticket is verified");

    private final String description;

    LicenceState(String description) {
        this.description = description;
    }

    /** The state in one line, for the log and for a window. */
    public String description() {
        return description;
    }

    /** True for the one state that is a verified ticket. */
    public boolean active() {
        return this == ACTIVE;
    }

    /**
     * True when a licence exists and is no longer valid: a revoked one, an
     * expired one, and one signed for somebody else. What this product draws
     * for a licensed account is then not drawn, rather than drawn as if the
     * check had passed.
     *
     * <p>A state that is not a refusal — no activation, no key, an unreadable
     * file — does not block: the launcher is the gate, and a client that
     * blocked on a file it could not read would break a game the launcher
     * started.</p>
     */
    public boolean blocksCosmetics() {
        return this == REFUSED || this == EXPIRED;
    }
}
