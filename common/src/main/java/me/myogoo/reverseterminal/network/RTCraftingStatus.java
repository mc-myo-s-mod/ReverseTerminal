package me.myogoo.reverseterminal.network;

import java.nio.ByteBuffer;

/** Only the counts displayed on the hammer tab. AE2 synchronizes jobs in its own menu. */
public record RTCraftingStatus(int cpus, int busy) {
    public static final RTCraftingStatus EMPTY = new RTCraftingStatus(0, 0);

    public byte[] encode() {
        return ByteBuffer.allocate(2 * Integer.BYTES).putInt(cpus).putInt(busy).array();
    }

    public static RTCraftingStatus decode(byte[] data) {
        if (data.length != 2 * Integer.BYTES) return EMPTY;
        var in = ByteBuffer.wrap(data);
        int cpus = in.getInt();
        int busy = in.getInt();
        return busy < 0 || busy > cpus ? EMPTY : new RTCraftingStatus(cpus, busy);
    }
}
