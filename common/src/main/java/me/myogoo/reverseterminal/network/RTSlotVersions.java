package me.myogoo.reverseterminal.network;

import java.nio.ByteBuffer;
import java.util.Arrays;

import net.minecraft.world.entity.player.Inventory;

/** A menu's changed inventory slots share one version, independently of the active ME grid. */
public final class RTSlotVersions {
    public static final long ALL = (1L << Inventory.INVENTORY_SIZE) - 1;
    private static final int BYTES = Integer.BYTES + Long.BYTES;
    private final int[] versions = new int[Inventory.INVENTORY_SIZE];
    private int sequence;

    public int get(int index) {
        return index >= 0 && index < versions.length ? versions[index] : 0;
    }

    public void clear() {
        Arrays.fill(versions, 0);
        sequence = 0;
    }

    public byte[] advance(long mask) {
        if (mask == 0 || (mask & ~ALL) != 0) throw new IllegalArgumentException("Invalid inventory mask");
        int next = nextVersion();
        apply(next, mask);
        return ByteBuffer.allocate(BYTES).putInt(next).putLong(mask).array();
    }

    public void accept(byte[] data) {
        if (data.length != BYTES) return;
        var buffer = ByteBuffer.wrap(data);
        int version = buffer.getInt();
        long mask = buffer.getLong();
        if (version <= 0 || version > RTRequest.MAX_SLOT_VERSION || mask == 0 || (mask & ~ALL) != 0) return;
        if (mask != ALL && (sequence == 0 || version != nextVersion())) return;
        apply(version, mask);
    }

    private int nextVersion() {
        return sequence == RTRequest.MAX_SLOT_VERSION ? 1 : sequence + 1;
    }

    private void apply(int version, long mask) {
        sequence = version;
        while (mask != 0) {
            versions[Long.numberOfTrailingZeros(mask)] = version;
            mask &= mask - 1;
        }
    }
}
