package com.multickworld.world;

/** A world operation refused or failed; the message is shown to the player as is. */
public final class WorldException extends RuntimeException {
    public WorldException(String message) {
        super(message);
    }

    public WorldException(String message, Throwable cause) {
        super(message, cause);
    }
}
