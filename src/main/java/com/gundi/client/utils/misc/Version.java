/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.gundi.client.utils.misc;

/**
 * A semantic version: {@code MAJOR.MINOR.PATCH}, an optional pre-release ({@code -beta}, {@code -beta.dev.42}) and
 * optional build metadata ({@code +1.21.11}), which is ignored. A leading {@code v} (as in Git tags) is allowed.
 */
public class Version implements Comparable<Version> {
    private final String string;
    private final int[] numbers = new int[3];
    /** The pre-release identifiers, empty for a release. */
    private final String[] pre;

    public Version(String string) {
        String s = string.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        int plus = s.indexOf('+');
        if (plus >= 0) s = s.substring(0, plus);
        this.string = s;

        int dash = s.indexOf('-');
        String core = dash >= 0 ? s.substring(0, dash) : s;
        pre = dash >= 0 ? s.substring(dash + 1).split("\\.") : new String[0];

        String[] split = core.split("\\.");
        if (split.length != 3) throw new IllegalArgumentException("Version string needs to have 3 numbers.");

        for (int i = 0; i < 3; i++) {
            try {
                numbers[i] = Integer.parseInt(split[i]);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Failed to parse version string.");
            }
        }
    }

    /** Parses a version, or returns null if it isn't one. */
    public static Version tryParse(String string) {
        try {
            return new Version(string);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public boolean isZero() {
        return numbers[0] == 0 && numbers[1] == 0 && numbers[2] == 0;
    }

    public boolean isHigherThan(Version version) {
        return compareTo(version) > 0;
    }

    /** Semantic-version order: numbers first, then a release beats its pre-releases, then the pre-release parts. */
    @Override
    public int compareTo(Version o) {
        for (int i = 0; i < 3; i++) {
            if (numbers[i] != o.numbers[i]) return Integer.compare(numbers[i], o.numbers[i]);
        }

        if (pre.length == 0 || o.pre.length == 0) return Integer.compare(o.pre.length == 0 ? 0 : 1, pre.length == 0 ? 0 : 1);

        for (int i = 0; i < Math.min(pre.length, o.pre.length); i++) {
            int c = comparePart(pre[i], o.pre[i]);
            if (c != 0) return c;
        }
        return Integer.compare(pre.length, o.pre.length);
    }

    private static int comparePart(String a, String b) {
        boolean an = a.chars().allMatch(Character::isDigit) && !a.isEmpty(), bn = b.chars().allMatch(Character::isDigit) && !b.isEmpty();
        if (an && bn) return Long.compare(Long.parseLong(a), Long.parseLong(b));
        if (an != bn) return an ? -1 : 1; // numbers sort before words
        return a.compareTo(b);
    }

    /** For showing to players: {@code 0.1.0 beta} (numbers plus the pre-release label, without build details). */
    public String display() {
        String core = numbers[0] + "." + numbers[1] + "." + numbers[2];
        return pre.length > 0 && !pre[0].isEmpty() && !Character.isDigit(pre[0].charAt(0)) ? core + " " + pre[0] : core;
    }

    @Override
    public String toString() {
        return string;
    }
}
