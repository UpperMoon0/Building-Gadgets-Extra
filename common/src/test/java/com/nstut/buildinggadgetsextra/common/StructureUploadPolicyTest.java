package com.nstut.buildinggadgetsextra.common;

import com.nstut.packetweave.api.ContextualTransferRegistry;
import com.nstut.packetweave.api.TransferId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class StructureUploadPolicyTest {
    @TempDir Path dir;
    private final UUID user = UUID.randomUUID();
    private final UUID staff = UUID.randomUUID();

    private StructureUploadPolicy policy(String text) throws IOException {
        return StructureUploadPolicy.load(Files.write(dir.resolve("policy"), text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test void missingFilePreservesAccessButBrokenPoliciesFailClosed() throws IOException {
        assertTrue(StructureUploadPolicy.load(dir.resolve("missing")).allows(user, false));
        assertTrue(policy("uploadPolicy=EVERYONE").allows(user, false));
        assertFalse(StructureUploadPolicy.load(dir).allows(user, true));
        for (String text : new String[]{"", "uploadPolicy=ops", "uploadPolicy=OPERATORS\nstaffUuids=1-1-1-1-1",
                "uploadPolicy=OPERATORS\nstaffUuids=" + staff + ",invalid", "uploadPolicy=DISABLED\nstaffUuids=" + staff}) {
            StructureUploadPolicy closed = policy(text);
            assertFalse(closed.allows(staff, true));
            assertFalse(closed.allows(user, false));
        }
    }

    @Test void reloadSupportsExplicitStaffDenialsAndNeverOpensOnReadFailure() throws IOException {
        Path file = dir.resolve("buildinggadgetsextra-uploads.properties");
        Files.write(file, ("uploadPolicy=ALLOWLIST\nstaffUuids=" + staff +
                "\nuploadAllowedUuids=" + user + "\nuploadDeniedUuids=" + user).getBytes(StandardCharsets.UTF_8));
        try {
            StructureUploadPolicy.start(dir);
            assertTrue(StructureUploadPolicy.current().allows(staff, false));
            assertFalse(StructureUploadPolicy.current().allows(user, true));
            assertFalse(StructureUploadPolicy.current().allows(UUID.randomUUID(), true));
            Files.write(file, ("uploadPolicy=EVERYONE\nuploadDeniedUuids=" + staff).getBytes(StandardCharsets.UTF_8));
            StructureUploadPolicy.reload();
            assertFalse(StructureUploadPolicy.current().allows(staff, true));
            assertTrue(StructureUploadPolicy.current().allows(user, false));
            Files.write(file, "uploadPolicy=DISABLED".getBytes(StandardCharsets.UTF_8));
            StructureUploadPolicy.reload();
            assertTrue(StructureUploadPolicy.current().loaded());
            Files.delete(file);
            StructureUploadPolicy.reload();
            assertFalse(StructureUploadPolicy.current().loaded());
            assertFalse(StructureUploadPolicy.current().allows(user, true));
        } finally { StructureUploadPolicy.stop(); }
    }

    @Test void revokedSenderLosesPartialTransfersWithoutAffectingOtherStaff() throws IOException {
        StructureUploadPolicy restricted = policy("uploadPolicy= operators \nstaffUuids=" + staff);
        ContextualTransferRegistry<String> transfers =
                new ContextualTransferRegistry<>(StructureTransfers.limits(), (id, op) -> true);
        TransferId first = new TransferId(ExtraConstants.MOD_ID, user, UUID.randomUUID());
        TransferId second = new TransferId(ExtraConstants.MOD_ID, staff, UUID.randomUUID());
        assertFalse(restricted.acceptSender(user, false, transfers));
        assertTrue(restricted.acceptSender(user, true, transfers));
        assertTrue(restricted.acceptSender(staff, false, transfers));
        for (TransferId id : new TransferId[]{first, second}) {
            assertTrue(transfers.beginBounded(id, 2, ExtraConstants.MAX_STRUCTURE_FILE_BYTES, "test"));
            assertTrue(transfers.accept(id, 0, new byte[]{1}));
        }
        assertFalse(restricted.acceptSender(user, false, transfers));
        assertNull(transfers.context(first));
        assertEquals(1, transfers.bufferedBytes());
        assertFalse(transfers.accept(first, 1, new byte[]{2}));
        assertNull(transfers.complete(first));
        assertTrue(transfers.accept(second, 1, new byte[]{2}));
        assertArrayEquals(new byte[]{1, 2}, transfers.complete(second));
        assertEquals(0, transfers.activeSessions());
        assertEquals(0, transfers.bufferedBytes());
    }
}
