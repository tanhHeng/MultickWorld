package com.multickworld.world;

import java.util.regex.Pattern;

/** A validated world name; {@link #MAIN} names the dedicated server's own world. */
public record WorldName(String value) {
    private static final Pattern VALID = Pattern.compile("[a-z0-9_-]{1,32}");
    public static final WorldName MAIN = new WorldName("main");

    /** @throws WorldException if {@code value} is not 1-32 characters of {@code a-z 0-9 _ -} */
    public WorldName {
        if (!VALID.matcher(value).matches()) {
            throw new WorldException("Invalid world name '" + value + "': use 1-32 characters of a-z, 0-9, _ and -");
        }
    }

    public boolean isMain() {
        return equals(MAIN);
    }

    @Override
    public String toString() {
        return value;
    }
}
