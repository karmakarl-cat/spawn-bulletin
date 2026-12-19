package dev.blockworks.bulletin;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput.OptionEntry;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public final class SpawnBulletin extends JavaPlugin implements Listener {
    private static final String ADMIN = "spawnbulletin.admin";
    private BulletinFile file;
    private BulletinFile.Snapshot active;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        file = new BulletinFile(getDataFolder().toPath().resolve("config.yml"));
        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("spawnbulletin")).setExecutor(this);
        reload(getServer().getConsoleSender());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(ADMIN)) {
            error(sender, "You do not have permission to edit the bulletin.");
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reload(sender);
            return true;
        }
        if (args.length != 0) {
            return false;
        }
        if (sender instanceof Player player && active != null) {
            open(player, active, active.bulletin(), false);
        } else {
            error(sender, "Open the editor in game after loading valid settings.");
        }
        return true;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (active == null || !active.bulletin().enabled()) {
            return;
        }
        Bulletin bulletin = active.bulletin();
        Player player = event.getPlayer();
        Component message = preview(bulletin, player);
        if (bulletin.channel() == Bulletin.Channel.CHAT) {
            player.sendMessage(message);
        } else {
            player.sendActionBar(message);
        }
    }

    private void reload(CommandSender sender) {
        try {
            active = file.load();
            sender.sendMessage(Component.text("Spawn bulletin settings loaded.", NamedTextColor.GREEN));
        } catch (IllegalArgumentException ex) {
            error(sender, ex.getMessage() + " The previous bulletin, if any, remains active.");
        } catch (IOException | InvalidConfigurationException ex) {
            error(sender, "Could not read config.yml. The previous bulletin, if any, remains active.");
        }
    }

    private void open(Player player, BulletinFile.Snapshot baseline, Bulletin draft, boolean previewed) {
        var channels = Arrays.stream(Bulletin.Channel.values())
                .map(channel -> OptionEntry.create(channel.key, Component.text(channel.label), draft.channel() == channel))
                .toList();
        var summary = previewed ? Component.text("Draft preview: ").append(preview(draft, player))
                : Component.text("This bulletin is sent only to the joining player. Use {player} for their name.");
        Dialog dialog = Dialog.create(factory -> factory.empty()
                .base(DialogBase.builder(Component.text("Spawn Bulletin", NamedTextColor.GREEN))
                        .body(List.of(DialogBody.item(ItemStack.of(Material.WRITABLE_BOOK)).build(),
                                DialogBody.plainMessage(summary, 300)))
                        .inputs(List.of(
                                DialogInput.bool("enabled", Component.text("Send on join")).initial(draft.enabled()).build(),
                                DialogInput.text("message", Component.text("Message")).width(300)
                                        .initial(draft.message()).maxLength(Bulletin.MESSAGE_LIMIT).build(),
                                DialogInput.text("color", Component.text("RGB color")).initial(draft.color()).maxLength(7).build(),
                                DialogInput.singleOption("channel", Component.text("Delivery"), channels).build()))
                        .build())
                .type(DialogType.multiAction(List.of(
                        button("Preview", NamedTextColor.YELLOW, action(player, baseline, false)),
                        button("Save", NamedTextColor.GREEN, action(player, baseline, true))),
                        button("Cancel", NamedTextColor.GRAY, null), 2)));
        player.showDialog(dialog);
    }

    private DialogAction action(Player owner, BulletinFile.Snapshot baseline, boolean save) {
        return DialogAction.customClick((view, audience) -> {
            if (!(audience instanceof Player player) || !owner.getUniqueId().equals(player.getUniqueId())) {
                return;
            }
            Runnable apply = () -> submit(player, baseline, view, save);
            if (getServer().isPrimaryThread()) {
                apply.run();
            } else if (isEnabled()) {
                getServer().getScheduler().runTask(this, apply);
            }
        }, ClickCallback.Options.builder().lifetime(Duration.ofMinutes(5)).uses(1).build());
    }

    private void submit(Player player, BulletinFile.Snapshot baseline, DialogResponseView view, boolean save) {
        if (!isEnabled() || !player.isOnline() || !player.hasPermission(ADMIN)) {
            return;
        }
        if (active != baseline) {
            error(player, "Settings changed while you were editing. Open the editor again.");
            return;
        }
        try {
            Boolean enabled = view.getBoolean("enabled");
            if (enabled == null) {
                throw new IllegalArgumentException("Send on join must be checked or unchecked.");
            }
            Bulletin draft = new Bulletin(enabled, view.getText("message"), view.getText("color"),
                    Bulletin.Channel.parse(view.getText("channel")));
            if (save) {
                active = file.save(baseline, draft);
                player.sendMessage(Component.text("Spawn bulletin saved.", NamedTextColor.GREEN));
            } else {
                open(player, baseline, draft, true);
            }
        } catch (IllegalArgumentException ex) {
            error(player, ex.getMessage());
            open(player, baseline, baseline.bulletin(), false);
        } catch (IllegalStateException ex) {
            error(player, ex.getMessage());
        } catch (IOException | InvalidConfigurationException ex) {
            error(player, "Could not save config.yml. Current settings are still active.");
        }
    }

    private static ActionButton button(String label, NamedTextColor color, DialogAction action) {
        return ActionButton.create(Component.text(label, color), null, 100, action);
    }

    private static Component preview(Bulletin bulletin, Player player) {
        return Component.text(bulletin.forPlayer(player.getName()), TextColor.fromHexString(bulletin.color()));
    }

    private static void error(CommandSender target, String message) {
        target.sendMessage(Component.text(message, NamedTextColor.RED));
    }
}
