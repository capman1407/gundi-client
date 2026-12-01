package com.gundi.client.ui.screens.more;

import com.gundi.client.GundiClient;
import com.gundi.client.systems.proxies.Proxies;
import com.gundi.client.systems.proxies.Proxy;
import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.core.Toasts;
import com.gundi.client.ui.render.UiIcons;
import com.gundi.client.ui.settings.SettingsPopout.Subject;
import com.gundi.client.ui.settings.extras.*;
import com.gundi.client.utils.misc.NbtUtils;
import com.gundi.client.utils.network.GundiExecutor;
import com.gundi.client.utils.render.color.Color;
import org.lwjgl.BufferUtils;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * The Proxies screen: your proxies (one can be on, picked with its dot), each with a live status, recheck, edit and
 * delete; New, Import from a .txt file, Check all and Remove dead; copy/paste; and the proxy settings below.
 */
public final class ProxiesPanel {
    private static final Color GREEN = new Color(94, 214, 130), RED = new Color(229, 72, 77), GREY = new Color(160, 160, 180);
    private static final long CONFIRM_MS = 3000;

    private ProxiesPanel() {}

    public static PanelScreen screen() {
        return new PanelScreen("Proxies", ProxiesPanel::subject);
    }

    private static Subject subject() {
        Proxies proxies = Proxies.get();
        proxies.settings.onActivated();
        return new Subject(Proxies.class, "Proxies", proxies.settings)
            .onClose(proxies::save)
            .extra(UiIcons::copy, "Copy proxies to the clipboard", () -> {
                if (NbtUtils.toClipboard(proxies)) Toasts.show("Copied ", "proxies");
            })
            .extra(UiIcons::paste, "Paste proxies from the clipboard", () -> {
                if (NbtUtils.fromClipboard(proxies)) Toasts.show("Pasted ", "proxies");
                else Toasts.show("The clipboard doesn't hold ", "proxies");
            })
            .extras(new ModuleExtras("Proxies").plain().content(ProxiesPanel::body));
    }

    private static Component body(ExtrasContext ctx) {
        long[] confirmUntil = {0};

        return new Column(
            new ItemList<>(ProxiesPanel::list, proxy -> row(ctx, proxy), "No proxies yet. Add one, or import a list."),
            new ButtonRow()
                .button(() -> "New", () -> openNew(ctx), "Add a proxy").primary()
                .button(() -> "Import…", () -> importFile(ctx), "Add every proxy in a .txt file, one per line"),
            new ButtonRow()
                .button(() -> Proxies.get().refreshing ? "Checking…" : "Check all", () -> Proxies.get().checkProxies(true), "Check whether each proxy works")
                .button(() -> System.currentTimeMillis() < confirmUntil[0] ? "Sure?" : "Remove dead", () -> {
                    if (Proxies.get().refreshing) return;
                    if (System.currentTimeMillis() < confirmUntil[0]) {
                        Proxies.get().clean();
                        confirmUntil[0] = 0;
                    } else {
                        confirmUntil[0] = System.currentTimeMillis() + CONFIRM_MS;
                    }
                }, "Delete every proxy that failed its check (click twice)")
        );
    }

    private static List<Proxy> list() {
        List<Proxy> list = new ArrayList<>();
        for (Proxy p : Proxies.get()) list.add(p);
        return list;
    }

    private static ListRow row(ExtrasContext ctx, Proxy proxy) {
        return new ListRow(() -> proxy.name.get())
            .subtitle(() -> proxy.type.get().toString().toLowerCase() + " · " + proxy.address.get() + ":" + proxy.port.get())
            .badge(() -> status(proxy), () -> statusColor(proxy))
            .toggle((r, x, y, s, c) -> UiIcons.radio(r, x, y, s, c, proxy.enabled.get()), () -> proxy.enabled.get(),
                () -> Proxies.get().setEnabled(proxy, !proxy.enabled.get()), "In use: click to turn off", "Use this proxy")
            .action(UiIcons::reset, "Check again", () -> GundiExecutor.execute(proxy::checkStatus))
            .action(UiIcons::pencil, "Edit", () -> ctx.openPage("Edit proxy", () -> new SettingsBody(proxy.settings), () -> {
                proxy.resolveAddress();
                GundiExecutor.execute(proxy::checkStatus);
                Proxies.get().save();
            }))
            .delete(() -> Proxies.get().remove(proxy));
    }

    private static String status(Proxy proxy) {
        return switch (proxy.status) {
            case ALIVE -> proxy.latency + " ms";
            case DEAD -> "Dead";
            case CHECKING -> "Checking…";
            case UNCHECKED -> "";
        };
    }

    private static Color statusColor(Proxy proxy) {
        return switch (proxy.status) {
            case ALIVE -> GREEN;
            case DEAD -> RED;
            default -> GREY;
        };
    }

    private static void openNew(ExtrasContext ctx) {
        Proxy proxy = new Proxy.Builder().build();
        ctx.openPage("New proxy", () -> new Column(
            new SettingsBody(proxy.settings),
            new ButtonRow().button(() -> "Add", () -> {
                if (!proxy.resolveAddress()) {
                    Toasts.show("Couldn't find that address");
                    return;
                }
                if (!Proxies.get().add(proxy)) {
                    Toasts.show("That proxy is already added");
                    return;
                }
                GundiExecutor.execute(proxy::checkStatus);
                ctx.back();
            }, null).primary()
        ));
    }

    private static void importFile(ExtrasContext ctx) {
        PointerBuffer filters = BufferUtils.createPointerBuffer(1);
        filters.put(MemoryUtil.memASCII("*.txt"));
        filters.rewind();
        String path = TinyFileDialogs.tinyfd_openFileDialog("Import proxies", null, filters, null, false);
        if (path == null) return;

        File file = new File(path);
        Proxies.ImportResult result;
        try {
            result = Proxies.get().importFile(file);
        } catch (Exception e) {
            GundiClient.LOG.error("Could not import proxies from {}", file, e);
            Toasts.show("Couldn't read ", file.getName());
            return;
        }

        ctx.openPage("Imported " + file.getName(), () -> {
            Column column = new Column(new TextBlock("Added (highlight)" + result.added() + "(default) proxies."
                + (result.problems().isEmpty() ? "" : " " + result.problems().size() + " lines were skipped:")));
            for (String problem : result.problems()) {
                TextBlock line = new TextBlock(problem);
                line.color = t -> t.textFaint;
                column.add(line);
            }
            column.add(new ButtonRow().button(() -> "Check them now", () -> {
                Proxies.get().checkProxies(false);
                ctx.back();
            }, null).primary());
            return column;
        });
    }
}
