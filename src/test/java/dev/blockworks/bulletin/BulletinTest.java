package dev.blockworks.bulletin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class BulletinTest {
    @TempDir
    Path directory;

    @Test
    void templateRemainsPlainText() {
        Bulletin value = new Bulletin(true, "Hi, {player}! <click>\u2605", "#aBC012", Bulletin.Channel.CHAT);
        assertEquals("Hi, ExamplePlayer! <click>\u2605", value.forPlayer("ExamplePlayer"));
    }

    @Test
    void rejectsMalformedInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> new Bulletin(true, "a".repeat(161), "#123456", Bulletin.Channel.CHAT));
        assertThrows(IllegalArgumentException.class,
                () -> new Bulletin(true, "a\nb", "#123456", Bulletin.Channel.CHAT));
        assertThrows(IllegalArgumentException.class,
                () -> new Bulletin(true, "ok", "gold", Bulletin.Channel.CHAT));
        assertThrows(IllegalArgumentException.class, () -> Bulletin.Channel.parse(null));
    }

    @Test
    void savePersistsAllFieldsAndPreservesComments() throws Exception {
        Path path = directory.resolve("config.yml");
        Files.writeString(path, "# Synthetic server bulletin\nenabled: true\nmessage: Welcome\ncolor: '#123456'\nchannel: chat\n");
        BulletinFile file = new BulletinFile(path);
        Bulletin draft = new Bulletin(false, "Good morning", "#AACCDD", Bulletin.Channel.ACTIONBAR);
        assertEquals(draft, file.save(file.load(), draft).bulletin());
        assertEquals(draft, file.load().bulletin());
        assertTrue(Files.readString(path).contains("# Synthetic server bulletin"));
    }

    @Test
    void staleDraftCannotOverwriteDiskEdit() throws Exception {
        Path path = directory.resolve("config.yml");
        String initial = "enabled: true\nmessage: Welcome\ncolor: '#123456'\nchannel: chat\n";
        Files.writeString(path, initial);
        BulletinFile file = new BulletinFile(path);
        var baseline = file.load();
        String external = initial.replace("Welcome", "Updated elsewhere");
        Files.writeString(path, external);
        assertThrows(IllegalStateException.class, () -> file.save(baseline, baseline.bulletin()));
        assertEquals(external, Files.readString(path));
    }

    @Test
    void yamlTypesMustMatchTheEditor() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("enabled: 'true'\nmessage: Welcome\ncolor: '#123456'\nchannel: chat\n");
        assertThrows(IllegalArgumentException.class, () -> Bulletin.read(yaml));
    }
}
