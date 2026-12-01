/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.utils.misc;

import meteordevelopment.orbit.EventBus;
import meteordevelopment.orbit.ICancellable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Orbit's event bus with optional timing: while {@link #enabled}, it measures how long all listeners of each event
 * type take. Used by {@code .gundi perf}. When off, the only cost is one boolean check per post.
 * <p>
 * Times are inclusive: an event posted from inside another event's listener is counted in both.
 */
public class ProfilingEventBus extends EventBus {
    public static volatile boolean enabled;
    private static volatile long startedAt;

    private static final Map<Class<?>, Stat> stats = new ConcurrentHashMap<>();

    public static final class Stat {
        public final Class<?> type;
        final LongAdder nanos = new LongAdder();
        final LongAdder calls = new LongAdder();
        volatile long max;

        Stat(Class<?> type) {
            this.type = type;
        }

        public long nanos() {
            return nanos.sum();
        }

        public long calls() {
            return calls.sum();
        }

        public long max() {
            return max;
        }
    }

    @Override
    public <T> T post(T event) {
        if (!enabled) return super.post(event);
        long t = System.nanoTime();
        try {
            return super.post(event);
        } finally {
            record(event, System.nanoTime() - t);
        }
    }

    @Override
    public <T extends ICancellable> T post(T event) {
        if (!enabled) return super.post(event);
        long t = System.nanoTime();
        try {
            return super.post(event);
        } finally {
            record(event, System.nanoTime() - t);
        }
    }

    private static void record(Object event, long nanos) {
        Stat s = stats.computeIfAbsent(event.getClass(), Stat::new);
        s.nanos.add(nanos);
        s.calls.increment();
        if (nanos > s.max) s.max = nanos;
    }

    public static void start() {
        stats.clear();
        startedAt = System.nanoTime();
        enabled = true;
    }

    public static void stop() {
        enabled = false;
    }

    /** Seconds since {@link #start()}. */
    public static double seconds() {
        return startedAt == 0 ? 0 : (System.nanoTime() - startedAt) / 1e9;
    }

    /** Stats sorted by total time, highest first. */
    public static List<Stat> snapshot() {
        List<Stat> list = new ArrayList<>(stats.values());
        list.sort((a, b) -> Long.compare(b.nanos(), a.nanos()));
        return list;
    }
}
