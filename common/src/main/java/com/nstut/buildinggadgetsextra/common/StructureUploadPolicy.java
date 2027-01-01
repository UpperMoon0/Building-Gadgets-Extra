package com.nstut.buildinggadgetsextra.common;

import com.nstut.packetweave.api.ContextualTransferRegistry;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

/** Server-owned policy. Only the mode and staff list are cached, never a player's permissions. */
public final class StructureUploadPolicy {
    private enum Access { EVERYONE, OPERATORS, ALLOWLIST, DISABLED }
    private static final Logger LOG = Logger.getLogger(ExtraConstants.MOD_ID);
    private static final StructureUploadPolicy CLOSED = new StructureUploadPolicy(Access.DISABLED, new HashSet<>());
    private static volatile StructureUploadPolicy server = CLOSED;
    private static Path configPath;
    private final Set<UUID> denied = new HashSet<>();

    private final Access access;
    private final Set<UUID> staff;

    private StructureUploadPolicy(Access access, Set<UUID> staff) {
        this.access = access;
        this.staff = staff;
    }

    public static void start(Path configDir) {
        configPath = configDir.resolve("buildinggadgetsextra-uploads.properties");
        server = load(configPath);
        LOG.info("Building Gadgets Extra structure upload policy = " + server.access);
    }

    public static StructureUploadPolicy current() { return server; }
    public static void stop() { server = CLOSED; configPath = null; }

    public boolean loaded() { return this != CLOSED; }

    public static String reload() {
        server = configPath == null ? CLOSED : load(configPath, true);
        return server.summary();
    }

    public String summary() {
        if (this == CLOSED) return "Structure uploads disabled. Check the upload policy file.";
        return "Structure uploads = " + access + " (allow " + staff.size() + ", deny " + denied.size() + ")";
    }

    static StructureUploadPolicy load(Path path) { return load(path, false); }

    private static StructureUploadPolicy load(Path path, boolean reload) {
        try {
            if (!reload && Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) {
                return new StructureUploadPolicy(Access.EVERYONE, new HashSet<>());
            }
            Properties properties = new Properties();
            try (InputStream stream = Files.newInputStream(path)) {
                properties.load(stream);
            }
            Access mode = Access.valueOf(properties.getProperty("uploadPolicy", "").trim().toUpperCase(Locale.ROOT));
            Set<UUID> staff = new HashSet<>();
            read(properties, "staffUuids", staff);
            read(properties, "uploadAllowedUuids", staff);
            StructureUploadPolicy policy = new StructureUploadPolicy(mode, staff);
            read(properties, "uploadDeniedUuids", policy.denied);
            return policy;
        } catch (IOException | IllegalArgumentException | SecurityException failure) {
            LOG.warning("Invalid or unreadable " + path + ". Structure uploads disabled until a valid reload or restart.");
            return CLOSED;
        }
    }

    private static void read(Properties values, String key, Set<UUID> result) {
        String list = values.getProperty(key, "").trim();
        if (list.isEmpty()) return;
        for (String entry : list.split(",", -1)) {
            String text = entry.trim();
            UUID id = UUID.fromString(text);
            if (!id.toString().equalsIgnoreCase(text)) throw new IllegalArgumentException();
            result.add(id);
        }
    }

    public boolean allows(UUID sender, boolean operator) {
        return sender != null && !denied.contains(sender) && (access == Access.EVERYONE
                || (access == Access.ALLOWLIST && staff.contains(sender))
                || (access == Access.OPERATORS && (operator || staff.contains(sender))));
    }

    public boolean acceptSender(UUID sender, boolean operator, ContextualTransferRegistry<?> transfers) {
        if (allows(sender, operator)) return true;
        transfers.cancelOwner(sender);
        return false;
    }

    public String status(UUID sender, boolean operator) {
        return "Structure uploads = " + access + (allows(sender, operator) ? " (allowed)" : " (denied)");
    }
}
