package dev.blockworks.bulletin;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

final class BulletinFile {
    record Snapshot(byte[] source, Bulletin bulletin) {}

    private static final int CONFIG_LIMIT = 16 * 1024;
    private final Path path;

    BulletinFile(Path path) {
        this.path = path;
    }

    Snapshot load() throws IOException, InvalidConfigurationException {
        byte[] source = readBytes();
        return new Snapshot(source, Bulletin.read(parse(source)));
    }

    Snapshot save(Snapshot baseline, Bulletin draft) throws IOException, InvalidConfigurationException {
        if (!Arrays.equals(baseline.source(), readBytes())) {
            throw new IllegalStateException("The file changed on disk. Reload it, then reopen the editor.");
        }
        YamlConfiguration yaml = parse(baseline.source());
        draft.writeTo(yaml);
        byte[] next = yaml.saveToString().getBytes(StandardCharsets.UTF_8);
        Path temporary = Files.createTempFile(path.getParent(), "bulletin-", ".tmp");
        try {
            Files.write(temporary, next);
            if (!Arrays.equals(baseline.source(), readBytes())) {
                throw new IllegalStateException("The file changed on disk. Reload it, then reopen the editor.");
            }
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
        return new Snapshot(next, draft);
    }

    private byte[] readBytes() throws IOException {
        try (var source = Files.newInputStream(path)) {
            byte[] data = source.readNBytes(CONFIG_LIMIT + 1);
            if (data.length > CONFIG_LIMIT) {
                throw new IOException("Configuration is too large.");
            }
            return data;
        }
    }

    private static YamlConfiguration parse(byte[] source) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().parseComments(true);
        yaml.loadFromString(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(source)).toString());
        return yaml;
    }
}
