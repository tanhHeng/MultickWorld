package com.multickworld.text;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.multickworld.MultickWorld;
import com.multickworld.world.WorldName;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

public final class Messages {
    private static final String[] LANGUAGES = {"en_us", "zh_cn"};
    private static final Pattern FORMAT = Pattern.compile("%(?:(\\d+)\\$)?s|%%|%");
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private record Catalog(Map<String, Map<String, String>> builtins, Map<String, Map<String, String>> languages) { }
    private static volatile Catalog catalog;

    private Messages() {
    }

    public static void load() {
        Path directory = FabricLoader.getInstance().getConfigDir().resolve("multickworld/lang");
        var builtins = new HashMap<String, Map<String, String>>();
        var languages = new HashMap<String, Map<String, String>>();
        try {
            Files.createDirectories(directory);
        } catch (IOException failure) {
            MultickWorld.LOGGER.warn("Cannot create {}", directory, failure);
        }
        for (String language : LANGUAGES) {
            String path = "/assets/multickworld/lang/" + language + ".json";
            try (var stream = Messages.class.getResourceAsStream(path)) {
                byte[] bytes = stream.readAllBytes();
                builtins.put(language, parse(new String(bytes, StandardCharsets.UTF_8)));
                Path file = directory.resolve(language + ".json");
                if (Files.notExists(file)) Files.write(file, bytes, java.nio.file.StandardOpenOption.CREATE_NEW);
            } catch (IOException failure) {
                MultickWorld.LOGGER.warn("Cannot load or export {}", path, failure);
            }
        }
        languages.putAll(builtins);
        try (var files = Files.newDirectoryStream(directory, "*.json")) {
            for (Path file : files) {
                String filename = file.getFileName().toString();
                String language = filename.substring(0, filename.length() - 5);
                try {
                    var values = new HashMap<>(builtins.getOrDefault(language, Map.of()));
                    values.putAll(parse(Files.readString(file)));
                    languages.put(language, Map.copyOf(values));
                } catch (IOException failure) {
                    MultickWorld.LOGGER.warn("Ignoring {}: {}", file, failure.getMessage());
                }
            }
        } catch (IOException | java.nio.file.DirectoryIteratorException failure) {
            MultickWorld.LOGGER.warn("Cannot list {}", directory, failure);
        }
        catalog = new Catalog(Map.copyOf(builtins), Map.copyOf(languages));
    }

    private static Map<String, String> parse(String json) throws IOException {
        try (var reader = new JsonReader(new StringReader(json))) {
            if (reader.peek() != JsonToken.BEGIN_OBJECT) throw new IOException("Expected a JSON object");
            reader.beginObject();
            var values = new HashMap<String, String>();
            while (reader.hasNext()) {
                String key = reader.nextName();
                if (reader.peek() != JsonToken.STRING) throw new IOException("Expected a string for " + key);
                values.put(key, reader.nextString());
            }
            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IOException("Trailing data");
            return Map.copyOf(values);
        }
    }

    public static String language(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer player ? language(player) : "en_us";
    }

    public static String language(ServerPlayer player) {
        //? if >=1.20.2 {
        return player.clientInformation().language().toLowerCase(Locale.ROOT);
        //?} else {
        /*return ((ClientLanguage) player).multickworld$language().toLowerCase(Locale.ROOT);
        *///?}
    }

    public static Optional<Component> message(String language, String key, Object... args) {
        return Optional.ofNullable(render(language, key, args, false));
    }

    public static Component failure(String language, String key, Object... args) {
        return render(language, key, args, true);
    }

    private static Component render(String language, String key, Object[] args, boolean failure) {
        var snapshot = catalog;
        var languages = snapshot.languages();
        String locale = language;
        String value = languages.getOrDefault(locale, Map.of()).get(key);
        if (value == null || failure && value.isEmpty()) {
            locale = "en_us";
            value = languages.getOrDefault(locale, Map.of()).get(key);
        }
        if (value != null && value.isEmpty() && !failure) return null;
        MutableComponent line = tryFormat(language, locale, key, value, args);
        if (line == null) {
            var builtins = snapshot.builtins();
            line = tryFormat(language, locale, key, builtins.getOrDefault(locale, Map.of()).get(key), args);
            if (line == null && !locale.equals("en_us")) {
                line = tryFormat(language, "en_us", key, builtins.getOrDefault("en_us", Map.of()).get(key), args);
            }
        }
        if (line == null) {
            if (WARNED.add(key)) MultickWorld.LOGGER.warn("Missing message: {}", key);
            return literal(key);
        }
        return switch (key) {
            case "multickworld.world.creating", "multickworld.world.starting" -> line.withStyle(ChatFormatting.GRAY);
            case "multickworld.world.moved" -> line.withStyle(ChatFormatting.YELLOW);
            case "multickworld.list.running" -> bullet(ChatFormatting.GREEN, line);
            case "multickworld.list.stopped" -> bullet(ChatFormatting.GRAY, line);
            default -> line;
        };
    }

    private static MutableComponent tryFormat(String language, String locale, String key, String value, Object[] args) {
        if (value == null || value.isEmpty()) return null;
        try {
            return format(language, value, args);
        } catch (IllegalArgumentException invalid) {
            if (WARNED.add(locale + ":" + key + ":" + value)) {
                MultickWorld.LOGGER.warn("Invalid message {} in {}: {}", key, locale, invalid.getMessage());
            }
            return null;
        }
    }

    private static Component bullet(ChatFormatting color, Component line) {
        return literal("").append(literal("● ").withStyle(color)).append(line);
    }

    private static MutableComponent literal(String text) {
        //? if >=1.19 {
        return Component.literal(text);
        //?} else {
        /*return new net.minecraft.network.chat.TextComponent(text);
        *///?}
    }

    private static MutableComponent format(String language, String format, Object[] args) {
        var result = literal("");
        var matcher = FORMAT.matcher(format);
        int end = 0;
        int next = 0;
        while (matcher.find()) {
            if (matcher.start() != end) result.append(format.substring(end, matcher.start()));
            end = matcher.end();
            if (matcher.group().equals("%%")) {
                result.append("%");
                continue;
            }
            int index = matcher.group(1) == null ? next++ : Integer.parseInt(matcher.group(1)) - 1;
            if (matcher.group().equals("%") || index < 0 || index >= args.length) {
                throw new IllegalArgumentException("Invalid placeholder: " + matcher.group());
            }
            Object arg = args[index];
            if (arg instanceof WorldName name) result.append(world(language, name));
            else if (arg instanceof Component component) result.append(component);
            else result.append((String) arg);
        }
        if (end != format.length()) result.append(format.substring(end));
        return result;
    }

    public static Component world(String language, WorldName name) {
        var result = literal(name.value()).withStyle(ChatFormatting.AQUA);
        String command = "/world tp " + name.value();
        //? if >=1.21.5 {
        result.withStyle(style -> style.withClickEvent(new ClickEvent.SuggestCommand(command)));
        message(language, "multickworld.world.hover", name.value()).ifPresent(hover ->
                result.withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(hover))));
        //?} else {
        /*result.withStyle(style -> style.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command)));
        message(language, "multickworld.world.hover", name.value()).ifPresent(hover ->
                result.withStyle(style -> style.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))));
        *///?}
        return result;
    }
}
