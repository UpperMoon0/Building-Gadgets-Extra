package com.nstut.buildinggadgetsextra.common;

/** Shared validation for dimensions supplied by untrusted structure files. */
public final class StructureLimits {
    private StructureLimits() {}

    /**
     * Returns the structure volume when all dimensions are positive and within the configured limit.
     * Returns -1 when the dimensions are invalid, too large, or overflow a signed long.
     */
    public static long checkedVolume(int x, int y, int z) {
        return checkedVolume(x, y, z, (int) ExtraConstants.MAX_STRUCTURE_BLOCKS);
    }

    public static long checkedVolume(int x, int y, int z, int maxVolume) {
        if (x <= 0 || y <= 0 || z <= 0 || maxVolume <= 0
                || maxVolume > ExtraConstants.HARD_MAX_COPY_VOLUME) return -1L;
        try {
            long xy = Math.multiplyExact((long) x, (long) y);
            long volume = Math.multiplyExact(xy, (long) z);
            return volume <= maxVolume ? volume : -1L;
        } catch (ArithmeticException overflow) {
            return -1L;
        }
    }

    /** BG2 sends an uncompressed int per position, plus palette and coordinate metadata. */
    public static boolean fitsIndexArray(long volume) {
        return volume>0 && volume<ExtraConstants.MAX_STRUCTURE_FILE_BYTES/Integer.BYTES;
    }

    /** The native Cut check multiplies size by cost in a signed int. */
    public static int affordableCutCeiling(int configured,int cost,boolean creative) {
        return creative || cost<=0 ? configured : Math.min(configured,Integer.MAX_VALUE/cost);
    }

    /** Prevent a crafted palette from allocating more entries than its declared structure can contain. */
    public static boolean validPaletteEntryCount(int entries, long volume) {
        return validPaletteEntryCount(entries, volume, (int) ExtraConstants.MAX_STRUCTURE_BLOCKS);
    }

    public static boolean validPaletteEntryCount(int entries, long volume, int maxVolume) {
        return maxVolume > 0 && maxVolume <= ExtraConstants.HARD_MAX_COPY_VOLUME
                && entries >= 0 && volume >= 0 && volume <= maxVolume
                && entries <= volume && entries <= maxVolume;
    }

    /** Validate a palette position before retaining it in an import-side lookup table. */
    public static boolean isWithinBounds(int x, int y, int z, int sizeX, int sizeY, int sizeZ) {
        return sizeX > 0 && sizeY > 0 && sizeZ > 0
                && x >= 0 && y >= 0 && z >= 0
                && x < sizeX && y < sizeY && z < sizeZ;
    }
}
