package dev.blockworks.bulletin;

import java.util.Objects;
import org.bukkit.configuration.file.YamlConfiguration;

record Bulletin(boolean enabled, String message, String color, Channel channel) {
    static final int MESSAGE_LIMIT = 160;

    enum Channel {
        ACTIONBAR("actionbar", "Action bar"),
        CHAT("chat", "Chat");

        final String key;
        final String label;

        Channel(String key, String label) {
            this.key = key;
            this.label = label;
        }

        static Channel parse(String key) {
            for (Channel candidate : values()) {
                if (candidate.key.equals(key)) {
                    return candidate;
                }
            }
            throw new IllegalArgumentException("Channel must be actionbar or chat.");
        }
    }

    Bulletin {
        if (message == null || message.isBlank() || message.length() > MESSAGE_LIMIT
                || message.codePoints().anyMatch(code -> Character.isISOControl(code)
                    || code == 0x2028 || code == 0x2029)) {
            throw new IllegalArgumentException("Message must be one line of 1–160 characters.");
        }
        if (color == null || !color.matches("#[0-9A-Fa-f]{6}")) {
            throw new IllegalArgumentException("Color must be a six-digit RGB value such as #C3EC9F.");
        }
        Objects.requireNonNull(channel);
    }

    static Bulletin read(YamlConfiguration yaml) {
        if (!yaml.isBoolean("enabled")) {
            throw new IllegalArgumentException("Enabled must be true or false.");
        }
        if (!yaml.isString("message") || !yaml.isString("color") || !yaml.isString("channel")) {
            throw new IllegalArgumentException("Message, color and channel must be text.");
        }
        return new Bulletin(yaml.getBoolean("enabled"), yaml.getString("message"),
                yaml.getString("color"), Channel.parse(yaml.getString("channel")));
    }

    String forPlayer(String name) {
        return message.replace("{player}", name);
    }

    void writeTo(YamlConfiguration yaml) {
        yaml.set("enabled", enabled);
        yaml.set("message", message);
        yaml.set("color", color);
        yaml.set("channel", channel.key);
    }
}
