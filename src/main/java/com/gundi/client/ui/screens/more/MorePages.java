package com.gundi.client.ui.screens.more;

import com.gundi.client.pathing.PathManagers;
import com.gundi.client.settings.Settings;
import com.gundi.client.systems.config.Config;
import com.gundi.client.systems.friends.Friend;
import com.gundi.client.systems.friends.Friends;
import com.gundi.client.ui.components.Button;
import com.gundi.client.ui.components.TextField;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.Toasts;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.settings.SettingsPopout.Subject;
import com.gundi.client.ui.settings.extras.*;
import com.gundi.client.utils.misc.ISerializable;
import com.gundi.client.utils.misc.NbtUtils;
import com.gundi.client.utils.network.GundiExecutor;
import net.minecraft.client.network.PlayerListEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.gundi.client.GundiClient.mc;

/** What the More menu's panel pages show: Client settings, Friends and the path manager (Baritone). */
public final class MorePages {
    public static final double PANEL_WIDTH = 320;
    private static final int SUGGESTIONS = 5;

    private MorePages() {}

    /** Copy and paste header buttons for something saved as NBT. */
    private static Subject clipboard(Subject subject, ISerializable<?> what, String name) {
        return subject
            .extra(UiIcons::copy, "Copy " + name + " to the clipboard", () -> {
                if (NbtUtils.toClipboard(what)) Toasts.show("Copied ", name);
            })
            .extra(UiIcons::paste, "Paste " + name + " from the clipboard", () -> {
                if (NbtUtils.fromClipboard(what)) Toasts.show("Pasted ", name);
                else Toasts.show("The clipboard doesn't hold ", name);
            });
    }

    // Client settings

    public static Subject clientSettings() {
        Config config = Config.get();
        config.settings.onActivated();

        Subject subject = new Subject(config, "Client settings", config.settings).searchable()
            .extras(new ModuleExtras("Prefix").plain()
                .warning(MorePages::prefixWarning)
                .content(ctx -> new When(() -> prefixWarning() != null,
                    new ButtonRow().button(() -> "Reset prefix to .", () -> config.prefix.set("."), "Use the default command prefix"))));
        return clipboard(subject, config, "client settings");
    }

    /** Why the command prefix is risky, or null if it's fine. */
    private static String prefixWarning() {
        String prefix = Config.get().prefix.get();
        if (prefix.isBlank()) return "The command prefix is empty, so every chat message is read as a command. You can't chat.";
        if (prefix.equals("/")) return "'/' is Minecraft's own command prefix, so Gundi and Minecraft commands clash.";
        if (prefix.length() > 7) return "That's a long prefix: you'll type \"" + prefix + "\" before every command.";
        return null;
    }

    // Path manager (Baritone)

    public static boolean hasPathManager() {
        return PathManagers.get().getSettings().get().sizeGroups() > 0;
    }

    public static Subject pathManager() {
        Settings settings = PathManagers.get().getSettings().get();
        settings.onActivated();
        return new Subject(PathManagers.get(), PathManagers.get().getName(), settings).searchable()
            .onClose(() -> PathManagers.get().getSettings().save());
    }

    // Friends

    public static Subject friends() {
        // Heads download in the background, like before.
        for (Friend friend : Friends.get()) {
            if (friend.headTextureNeedsUpdate()) GundiExecutor.execute(friend::updateInfo);
        }

        Subject subject = new Subject(Friends.class, "Friends", new Settings()).noReset()
            .extras(new ModuleExtras("Friends").plain().content(ctx -> friendsBody()));
        return clipboard(subject, Friends.get(), "friends");
    }

    private static Component friendsBody() {
        TextField name = new TextField("");
        name.placeholder = "Player name";
        name.filter = (text, c) -> c != ' ';
        Runnable add = () -> {
            if (addFriend(name.getText().trim())) name.setText("");
        };
        name.onCommit = text -> add.run();

        AddRow addRow = new AddRow(name, new Button("+ Add", add));

        ItemList<String> suggestions = new ItemList<>(() -> suggestions(name.getText().trim()),
            player -> new ListRow(player).tooltip("Online now").action(UiIcons::plus, "Add " + player, () -> {
                if (addFriend(player)) name.setText("");
            }), null);

        ItemList<Friend> friends = new ItemList<>(MorePages::friendList,
            friend -> new ListRow(friend::getName)
                .head(friend::getHead, () -> friend.getHead() != null && friend.getHead().needsRotate())
                .delete(() -> Friends.get().remove(friend)),
            "No friends yet. Add one by name above.");

        return new Column(addRow, suggestions, friends);
    }

    private static boolean addFriend(String name) {
        if (name.isEmpty()) return false;
        Friend friend = new Friend(name);
        if (!Friends.get().add(friend)) {
            Toasts.show(name, " is already a friend");
            return false;
        }
        GundiExecutor.execute(friend::updateInfo);
        return true;
    }

    private static List<Friend> friendList() {
        List<Friend> list = new ArrayList<>();
        for (Friend friend : Friends.get()) list.add(friend);
        return list;
    }

    /** Online players whose name contains what's typed, who aren't friends or you. */
    private static List<String> suggestions(String typed) {
        if (typed.isEmpty() || mc.getNetworkHandler() == null) return List.of();
        String q = typed.toLowerCase(Locale.ROOT);
        String self = mc.getSession().getUsername();
        List<String> out = new ArrayList<>();
        for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
            String player = entry.getProfile().name();
            if (player.equalsIgnoreCase(self) || player.equalsIgnoreCase(typed) || Friends.get().get(player) != null) continue;
            if (player.toLowerCase(Locale.ROOT).contains(q)) out.add(player);
            if (out.size() == SUGGESTIONS) break;
        }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    /** A text field with a button to its right. */
    private static class AddRow extends Component {
        private static final double BUTTON_W = 54;
        private final TextField field;
        private final Button button;

        AddRow(TextField field, Button button) {
            this.field = add(field);
            this.button = add(button);
            this.button.primary = true;
            height = TextField.HEIGHT;
        }

        @Override
        public void layout() {
            field.bounds(x, y, width - BUTTON_W - 4, TextField.HEIGHT);
            button.bounds(x + width - BUTTON_W, y, BUTTON_W, TextField.HEIGHT);
            super.layout();
        }
    }
}
