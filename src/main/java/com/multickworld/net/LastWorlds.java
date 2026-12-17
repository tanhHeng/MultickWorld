package com.multickworld.net;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.multickworld.world.WorldException;
import com.multickworld.world.WorldName;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class LastWorlds {
    private final Path path;
    private final Map<UUID, WorldName> worlds = new HashMap<>();

    LastWorlds(Path root) {
        path = root.resolve("multickworld/last-world.json");
        try {
            Files.createDirectories(path.getParent());
            try (var reader = Files.newBufferedReader(path)) {
                //? if >=1.18 {
                var json = JsonParser.parseReader(reader).getAsJsonObject();
                //?} else {
                /*var json = new JsonParser().parse(reader).getAsJsonObject();
                *///?}
                for (var entry : json.entrySet()) {
                    var value = entry.getValue();
                    if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) continue;
                    try {
                        worlds.put(UUID.fromString(entry.getKey()), new WorldName(value.getAsString()));
                    } catch (IllegalArgumentException | WorldException invalidEntry) {
                        // An invalid saved entry has no last world.
                    }
                }
            }
        } catch (NoSuchFileException missing) {
            // A new save has no last worlds yet.
        } catch (IOException failure) {
            throw new UncheckedIOException("Could not load " + path, failure);
        }
    }

    synchronized WorldName get(UUID player) {
        return worlds.getOrDefault(player, WorldName.MAIN);
    }

    synchronized void record(UUID player, WorldName world) {
        worlds.put(player, world);
        var json = new JsonObject();
        worlds.forEach((id, name) -> json.addProperty(id.toString(), name.value()));
        Path temp = path.resolveSibling("last-world.json.tmp");
        try {
            Files.writeString(temp, json.toString());
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException failure) {
            throw new UncheckedIOException("Could not write " + path, failure);
        }
    }
}
