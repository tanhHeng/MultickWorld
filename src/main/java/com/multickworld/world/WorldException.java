package com.multickworld.world;

import com.multickworld.text.Messages;

/** A world operation refused or failed. */
public final class WorldException extends RuntimeException {
    private final String key;
    private final Object[] args;

    public WorldException(String key, Object... args) {
        this(null, key, args);
    }

    public WorldException(Throwable cause, String key, Object... args) {
        super(cause);
        this.key = key;
        this.args = args;
    }

    public String key() {
        return key;
    }

    public Object[] args() {
        return args;
    }

    @Override public String getMessage() {
        return Messages.failure("en_us", key, args).getString();
    }
}
