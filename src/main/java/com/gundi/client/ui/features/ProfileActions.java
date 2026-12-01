package com.gundi.client.ui.features;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.gundi.client.GundiClient;
import com.gundi.client.systems.profiles.Profile;
import com.gundi.client.systems.profiles.Profiles;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.util.Util;
import org.apache.commons.io.FileUtils;
import org.lwjgl.BufferUtils;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * Everything the Configs tab does to profiles: load, save, create, rename, duplicate, delete, import and
 * export, plus remembering which profile is active (the profile system itself doesn't track that). The active profile's name is
 * kept in {@code <game dir>/gundi-client/gui/profiles.json}.
 *
 * <p>Methods that can fail return null on success, or a short message saying what went wrong.
 */
public final class ProfileActions {
    private static final File STATE_FILE = new File(new File(GundiClient.FOLDER, "gui"), "profiles.json");
    private static final String NAME_TAKEN = "A profile with that name already exists";

    private static String active;
    private static boolean stateLoaded;
    private static PointerBuffer nbtFilter;

    private ProfileActions() {}

    // Active profile

    /** The active profile, or null if none is (or it no longer exists). */
    public static Profile active() {
        loadState();
        return active == null ? null : Profiles.get().get(active);
    }

    public static boolean isActive(Profile p) {
        Profile a = active();
        return a != null && a == p;
    }

    private static void setActive(Profile p) {
        active = p == null ? null : p.name.get();
        saveState();
    }

    // Basic actions

    public static void load(Profile p) {
        p.load();
        setActive(p);
    }

    public static void save(Profile p) {
        p.save();
        setActive(p);
    }

    /** Saves the current setup as a new profile (modules and HUD) with the next free "Profile N" name. */
    public static Profile saveAsNew() {
        Profile p = new Profile();
        p.name.set(freeName("Profile"));
        p.modules.set(true);
        p.hud.set(true);
        Profiles.get().add(p); // also saves it
        setActive(p);
        return p;
    }

    /** A copy of the profile and its saved files, named "<name> copy". */
    public static Profile duplicate(Profile p) {
        Profile copy = new Profile();
        copy.fromTag(p.toTag());
        copy.name.set(freeName(p.name.get() + " copy"));

        try {
            File from = p.getSafeFile(), to = copy.getSafeFile();
            if (from != null && to != null && from.isDirectory()) FileUtils.copyDirectory(from, to);
        } catch (IOException e) {
            GundiClient.LOG.error("Could not copy profile {}", p.name.get(), e);
        }

        // Added directly: Profiles.add would save the current setup over the copied files.
        Profiles.get().getAll().add(copy);
        Profiles.get().save();
        return copy;
    }

    public static String rename(Profile p, String newName) {
        String name = newName.strip();
        if (name.isEmpty()) return "Names can't be empty";
        if (name.equals(p.name.get())) return null;

        Profile existing = Profiles.get().get(name);
        if (existing != null && existing != p) return NAME_TAKEN;

        boolean wasActive = isActive(p);
        File oldFolder = p.getSafeFile();
        String oldName = p.name.get();

        if (!p.name.set(name)) return "That name has characters that aren't allowed";
        File newFolder = p.getSafeFile();
        if (newFolder == null) {
            p.name.set(oldName);
            return "That name can't be used";
        }

        if (oldFolder != null && oldFolder.isDirectory() && !oldFolder.renameTo(newFolder)) {
            p.name.set(oldName);
            return "Couldn't rename the profile's folder";
        }

        Profiles.get().save();
        if (wasActive) setActive(p);
        return null;
    }

    public static void delete(Profile p) {
        if (isActive(p)) setActive(null);
        Profiles.get().remove(p);
    }

    private static String freeName(String base) {
        if (Profiles.get().get(base) == null) return base;
        int n = 2;
        while (Profiles.get().get(base + " " + n) != null) n++;
        return base + " " + n;
    }

    // Files

    public static void openFolder() {
        Profiles.FOLDER.mkdirs();
        Util.getOperatingSystem().open(Profiles.FOLDER);
    }

    /** Asks for a file and writes every file the profile has saved into it. Returns null when it worked (or was cancelled). */
    public static String export(Profile p) {
        String path = TinyFileDialogs.tinyfd_saveFileDialog("Export profile", p.name.get() + ".nbt", filter(), null);
        if (path == null) return null;
        Path target = Path.of(path.endsWith(".nbt") ? path : path + ".nbt");

        NbtCompound nbt = new NbtCompound();
        nbt.putString("name", p.name.get());

        try {
            File folder = p.getSafeFile();
            File[] files = folder != null ? folder.listFiles() : null;
            if (files != null) {
                for (File f : files) {
                    if (f.isFile() && f.getName().endsWith(".nbt")) nbt.put(f.getName(), NbtIo.read(f.toPath()));
                }
            }
            NbtIo.write(nbt, target);
            return null;
        } catch (IOException e) {
            GundiClient.LOG.error("Could not export profile {}", p.name.get(), e);
            return "Export failed: " + e.getMessage();
        }
    }

    /**
     * Asks for an exported profile file and adds it. The same format as the old Profiles tab uses.
     *
     * @return the imported profile, or null if cancelled
     * @throws IOException with a readable message if it failed
     */
    public static Profile importProfile() throws IOException {
        String path = TinyFileDialogs.tinyfd_openFileDialog("Import profile", null, filter(), null, false);
        if (path == null) return null;
        File file = new File(path);

        NbtCompound nbt = NbtIo.read(file.toPath());
        if (nbt == null) throw new IOException("Not a profile file");

        Profile p = new Profile();
        String name = nbt.getString("name", file.getName().replaceFirst("\\.nbt$", ""));
        if (!p.name.set(freeName(name))) throw new IOException("The profile's name isn't valid");

        File folder = p.getSafeFile();
        if (folder == null) throw new IOException("The profile's name isn't valid");
        folder.mkdirs();

        nbt.remove("name");
        for (Map.Entry<String, NbtElement> entry : nbt.entrySet()) {
            String fileName = entry.getKey();
            if (!fileName.endsWith(".nbt") || fileName.contains("/") || fileName.contains("\\")) continue;

            switch (fileName) {
                case "hud.nbt" -> p.hud.set(true);
                case "macros.nbt" -> p.macros.set(true);
                case "modules.nbt" -> p.modules.set(true);
                default -> p.waypoints.set(true);
            }

            File f = new File(folder, fileName).getCanonicalFile();
            if (!f.toPath().startsWith(folder.getCanonicalFile().toPath())) continue;
            if (entry.getValue() instanceof NbtCompound compound) NbtIo.write(compound, f.toPath());
        }

        Profiles.get().getAll().add(p);
        Profiles.get().save();
        return p;
    }

    private static PointerBuffer filter() {
        if (nbtFilter == null) {
            nbtFilter = BufferUtils.createPointerBuffer(1);
            ByteBuffer pattern = MemoryUtil.memASCII("*.nbt");
            nbtFilter.put(pattern);
            nbtFilter.rewind();
        }
        return nbtFilter;
    }

    // State

    private static void loadState() {
        if (stateLoaded) return;
        stateLoaded = true;
        if (!STATE_FILE.exists()) return;

        try {
            JsonObject json = JsonParser.parseString(Files.readString(STATE_FILE.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
            if (json.has("active")) active = json.get("active").getAsString();
        } catch (Exception e) {
            GundiClient.LOG.error("Could not read the active profile", e);
        }
    }

    private static void saveState() {
        stateLoaded = true;
        JsonObject json = new JsonObject();
        if (active != null) json.addProperty("active", active);

        try {
            STATE_FILE.getParentFile().mkdirs();
            Files.writeString(STATE_FILE.toPath(), json.toString(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            GundiClient.LOG.error("Could not save the active profile", e);
        }
    }
}
