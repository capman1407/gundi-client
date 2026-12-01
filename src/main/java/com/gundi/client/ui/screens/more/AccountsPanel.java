package com.gundi.client.ui.screens.more;

import com.gundi.client.settings.Settings;
import com.gundi.client.systems.accounts.*;
import com.gundi.client.systems.accounts.types.CrackedAccount;
import com.gundi.client.systems.accounts.types.MicrosoftAccount;
import com.gundi.client.systems.accounts.types.SessionAccount;
import com.gundi.client.systems.accounts.types.TheAlteningAccount;
import com.gundi.client.ui.components.TextField;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.Toasts;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.settings.SettingsPopout.Subject;
import com.gundi.client.ui.settings.extras.*;
import com.gundi.client.utils.network.GundiExecutor;
import com.gundi.client.utils.render.color.Color;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import static com.gundi.client.GundiClient.mc;

/**
 * The Accounts screen: your saved accounts (click one to log in; the one in use has a green badge), each with an info
 * page and delete, and forms to add Microsoft, cracked, session and The Altening accounts. Tokens are never shown,
 * only copied.
 */
public final class AccountsPanel {
    private static final Color IN_USE = new Color(94, 214, 130), BUSY = new Color(160, 160, 180);
    /** Accounts being logged in or added right now. */
    private static final Set<Account<?>> busy = Collections.synchronizedSet(new java.util.HashSet<>());
    private static boolean adding;

    private AccountsPanel() {}

    public static PanelScreen screen() {
        return new PanelScreen("Accounts", AccountsPanel::subject);
    }

    private static Subject subject() {
        return new Subject(Accounts.class, "Accounts", new Settings()).noReset()
            .extras(new ModuleExtras("Accounts").plain().content(AccountsPanel::body));
    }

    private static Component body(ExtrasContext ctx) {
        ItemList<Account<?>> list = new ItemList<>(AccountsPanel::accounts, account -> row(ctx, account),
            "No accounts yet. Add one below.");

        TextBlock addTitle = new TextBlock("Add an account");
        addTitle.color = t -> t.textFaint;

        return new Column(list, addTitle,
            new ButtonRow()
                .button(() -> "Microsoft", () -> microsoft(ctx), "Log in with a Microsoft account in your browser").primary()
                .button(() -> "Cracked", () -> form(ctx, "Cracked account", "Name", "Only works on offline-mode servers", true, CrackedAccount::new), null),
            new ButtonRow()
                .button(() -> "Session", () -> form(ctx, "Session account", "Access token", "A session's access token", false, SessionAccount::new), null)
                .button(() -> "The Altening", () -> form(ctx, "The Altening account", "Token", "A token from The Altening", false, TheAlteningAccount::new), null));
    }

    private static List<Account<?>> accounts() {
        List<Account<?>> list = new ArrayList<>();
        for (Account<?> a : Accounts.get()) list.add(a);
        return list;
    }

    private static boolean inUse(Account<?> account) {
        return mc.getSession().getUsername().equalsIgnoreCase(account.getUsername());
    }

    private static ListRow row(ExtrasContext ctx, Account<?> account) {
        ListRow row = new ListRow(account::getUsername)
            .head(() -> account.getCache().getHeadTexture(), () -> account.getCache().getHeadTexture() != null && account.getCache().getHeadTexture().needsRotate())
            .subtitle(() -> account.getType().toString())
            .badge(() -> busy.contains(account) ? "Logging in…" : inUse(account) ? "In use" : "", () -> busy.contains(account) ? BUSY : IN_USE)
            .tooltip("Click to log in")
            .action(UiIcons::dots, "Details", () -> ctx.openPage(account.getUsername(), () -> info(account)))
            .delete(() -> Accounts.get().remove(account));
        row.onClick(() -> login(account));
        return row;
    }

    private static void login(Account<?> account) {
        if (!busy.add(account)) return;
        GundiExecutor.execute(() -> {
            boolean ok = account.fetchInfo() && account.login();
            if (ok) Accounts.get().save();
            mc.execute(() -> {
                busy.remove(account);
                if (ok) Toasts.show("Logged in as ", account.getUsername());
                else Toasts.show("Couldn't log in as ", account.getUsername());
            });
        });
    }

    /** An account's details: type and name, and its token to copy (never shown). */
    private static Component info(Account<?> account) {
        Column column = new Column(
            new ListRow(account::getUsername).head(() -> account.getCache().getHeadTexture(), () -> account.getCache().getHeadTexture() != null && account.getCache().getHeadTexture().needsRotate()),
            new ListRow("Type").subtitle(() -> account.getType().toString())
        );
        if (account instanceof TokenAccount tokenAccount) {
            column.add(new ButtonRow().button(() -> "Copy token", () -> {
                mc.keyboard.setClipboard(tokenAccount.getToken());
                Toasts.show("Copied the token of ", account.getUsername());
            }, "The token isn't shown, so it can't leak in screenshots or streams"));
        }
        return column;
    }

    // Adding

    /** A one-field form (name or token) that adds the account. */
    private static void form(ExtrasContext ctx, String title, String label, String hint, boolean isName, Function<String, Account<?>> create) {
        ctx.openPage(title, () -> {
            TextField field = new TextField("");
            field.placeholder = label;
            // Minecraft names are printable ASCII without spaces.
            if (isName) field.filter = (text, c) -> c > 32 && c < 127;
            TextBlock note = new TextBlock(hint);
            note.color = t -> t.textFaint;

            Runnable add = () -> {
                String value = field.getText().trim();
                if (value.isEmpty() || adding) return;
                if (isName && value.length() > 16) {
                    Toasts.show("Names are at most 16 characters");
                    return;
                }
                Account<?> account = create.apply(value);
                if (Accounts.get().exists(account)) {
                    Toasts.show("That account is already added");
                    return;
                }
                addAccount(account, ctx::back);
            };
            field.onCommit = text -> add.run();

            return new Column(note, field, new ButtonRow().button(() -> adding ? "Adding…" : "Add", add, null).primary());
        });
    }

    /** Microsoft: the browser does the login; this page waits, with the link to copy and Cancel. */
    private static void microsoft(ExtrasContext ctx) {
        String[] url = new String[1];
        boolean[] done = new boolean[1];
        url[0] = MicrosoftLogin.getRefreshToken(refreshToken -> mc.execute(() -> {
            if (done[0]) return;
            done[0] = true;
            if (refreshToken != null) addAccount(new MicrosoftAccount(refreshToken), null);
            ctx.back();
        }));

        ctx.openPage("Microsoft account", () -> {
            TextBlock text = new TextBlock("Pick the account to log into in your browser. If it didn't open, copy the link into it.");
            return new Column(text, new ButtonRow()
                .button(() -> "Copy link", () -> {
                    mc.keyboard.setClipboard(url[0]);
                    Toasts.show("Copied the login link");
                }, null)
                .button(() -> "Cancel", ctx::back, null));
        }, () -> {
            // Leaving the page (back, Esc, Cancel) stops waiting for the browser.
            if (!done[0]) {
                done[0] = true;
                MicrosoftLogin.cancelLogin();
            }
        });
    }

    /** Checks the account, adds it, logs in and loads its head, like before. {@code then} runs on success. */
    private static void addAccount(Account<?> account, Runnable then) {
        adding = true;
        GundiExecutor.execute(() -> {
            if (!account.fetchInfo()) {
                mc.execute(() -> {
                    adding = false;
                    Toasts.show("Couldn't add that account");
                });
                return;
            }

            Accounts.get().add(account);
            if (account.login()) {
                if (account.getType() != AccountType.Cracked) account.getCache().loadHead();
                Accounts.get().save();
            }

            mc.execute(() -> {
                adding = false;
                Toasts.show("Added ", account.getUsername());
                if (then != null) then.run();
            });
        });
    }
}
