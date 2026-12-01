/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.utils.misc;

import java.util.ArrayList;
import java.util.List;

/**
 * In-game notifications, shown by the Notifications HUD element. The in-game counterpart of GUI v2's Toasts.
 * Safe to call from any thread (packet handlers run on the network thread).
 */
public final class Notifications {
    public enum Kind {
        Info,
        Good,
        Warning,
        Danger
    }

    public static final class Notification {
        public final String title;
        public final String text;
        public final Kind kind;
        /** System.nanoTime() when it was posted. */
        public final long created;
        /** Same key replaces the older notification instead of stacking (for example one per player's pops). */
        public final String key;

        Notification(String title, String text, Kind kind, String key) {
            this.title = title;
            this.text = text;
            this.kind = kind;
            this.key = key;
            this.created = System.nanoTime();
        }

        public double age() {
            return (System.nanoTime() - created) / 1e9;
        }
    }

    private static final int MAX = 32;
    private static final List<Notification> queue = new ArrayList<>();

    private Notifications() {}

    /** A notification that isn't queued, for previews. */
    public static Notification unqueued(String title, String text, Kind kind) {
        return new Notification(title, text, kind, null);
    }

    public static void post(String title, String text, Kind kind) {
        post(title, text, kind, null);
    }

    public static void post(String title, String text, Kind kind, String key) {
        synchronized (queue) {
            if (key != null) queue.removeIf(n -> key.equals(n.key));
            queue.add(new Notification(title, text == null ? "" : text, kind == null ? Kind.Info : kind, key));
            while (queue.size() > MAX) queue.removeFirst();
        }
    }

    /** Copies the live notifications into {@code out}, oldest first, and drops ones older than {@code lifetime} seconds. */
    public static void collect(List<Notification> out, double lifetime) {
        out.clear();
        synchronized (queue) {
            queue.removeIf(n -> n.age() > lifetime);
            out.addAll(queue);
        }
    }

    public static void clear() {
        synchronized (queue) {
            queue.clear();
        }
    }
}
