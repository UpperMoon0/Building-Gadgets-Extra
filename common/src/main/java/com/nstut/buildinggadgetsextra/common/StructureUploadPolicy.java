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
    private enum Access { EVERYONE, OPERATORS, DISABLED }
    private static final Logger LOG = Logger.getLogger(ExtraConstants.MOD_ID);
    private static final StructureUploadPolicy CLOSED = new StructureUploadPolicy(Access.DISABLED, new HashSet<>());
    private static volatile StructureUploadPolicy server = CLOSED;

    private final Access access;
    private final Set<UUID> staff;

    private StructureUploadPolicy(Access access, Set<UUID> staff) {
        this.access = access;
        this.staff = staff;
    }

    public static void start(Path configDir) {
        server = load(configDir.resolve("buildinggadgetsextra-uploads.properties"));
        LOG.info("Building Gadgets Extra structure upload policy = " + server.access);
    }

    public static StructureUploadPolicy current() { return server; }
    public static void stop() { server = CLOSED; }

    static StructureUploadPolicy load(Path path) {
        try {
            if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) {
                return new StructureUploadPolicy(Access.EVERYONE, new HashSet<>());
            }
            Properties properties = new Properties();
            try (InputStream stream = Files.newInputStream(path)) {
                properties.load(stream);
            }
            Access mode = Access.valueOf(properties.getProperty("uploadPolicy", "").trim().toUpperCase(Locale.ROOT));
            Set<UUID> staff = new HashSet<>();
            String list = properties.getProperty("staffUuids", "").trim();
            if (!list.isEmpty()) {
                for (String entry : list.split(",", -1)) {
                    String text = entry.trim();
                    UUID id = UUID.fromString(text);
                    if (!id.toString().equalsIgnoreCase(text)) throw new IllegalArgumentException();
                    staff.add(id);
                }
            }
            return new StructureUploadPolicy(mode, staff);
        } catch (IOException | IllegalArgumentException | SecurityException failure) {
            LOG.warning("Invalid or unreadable " + path + ". Structure uploads disabled until restart.");
            return CLOSED;
        }
    }

    public boolean allows(UUID sender, boolean operator) {
        return sender != null && (access == Access.EVERYONE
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
