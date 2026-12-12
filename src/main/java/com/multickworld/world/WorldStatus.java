package com.multickworld.world;

/** One row of {@code /world list}. {@code players} is 0 for a stopped world. */
public record WorldStatus(WorldName name, boolean running, int players) {
}
