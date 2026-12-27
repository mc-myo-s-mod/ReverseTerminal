package me.myogoo.reverseterminal.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import appeng.api.stacks.AEKey;
import appeng.menu.me.common.GridInventoryEntry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;

/**
 * AE2's clientbound packet only handles MEStorageMenu. Here identical AE keys and serials
 * travel alongside a foreign menu. Encode before sending so a large cell cannot cause
 * an oversized packet, and integrated and dedicated servers use the same representation.
 */
public final class RTWire {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int MAX_ROW = RTUpdate.MAX_BYTES - 1 - Integer.BYTES;
    static final int PAGE_ROWS = 512;
    static final int PAGE_BYTES = 64 * 1024;

    public record Frame(boolean last, boolean complete, List<GridInventoryEntry> entries) {}

    private RTWire() {}

    public static boolean write(RegistryAccess registries, Iterable<GridInventoryEntry> entries,
            Consumer<byte[]> sink) {
        var row = Unpooled.buffer(128, MAX_ROW);
        var packet = Unpooled.buffer(2048, RTUpdate.MAX_BYTES);
        boolean complete = true;
        try {
            var encode = rowEncoder(registries, row);
            packet.writeBoolean(false); // continuation, flipped on the final chunk
            for (var entry : entries) {
                try {
                    encode.accept(entry);
                } catch (RuntimeException ex) {
                    if (complete) LOG.warn("RT skipped an item that cannot be synchronized", ex);
                    complete = false;
                    continue;
                }
                if (row.readableBytes() + Integer.BYTES + packet.readableBytes() > RTUpdate.MAX_BYTES) {
                    sink.accept(bytes(packet));
                    packet.clear();
                    packet.writeBoolean(false);
                }
                packet.writeInt(row.readableBytes());
                packet.writeBytes(row);
            }
            if (packet.readableBytes() > 1) {
                packet.setBoolean(0, true);
                sink.accept(bytes(packet));
            }
            return complete;
        } finally {
            packet.release();
            row.release();
        }
    }

    /**
     * Encodes one page of a stable entry list and returns the next index, including rows
     * that could not be encoded. Even an empty final page ends the snapshot.
     */
    public static int writePage(RegistryAccess registries, List<GridInventoryEntry> entries, int start,
            Consumer<byte[]> sink) {
        int size = entries.size();
        Objects.checkFromIndexSize(start, 0, size);
        int end = start + Math.min(PAGE_ROWS, size - start);
        var row = Unpooled.buffer(128, MAX_ROW);
        var packet = Unpooled.buffer(2048, RTUpdate.MAX_BYTES);
        try {
            var encode = rowEncoder(registries, row);
            packet.writeBoolean(false);
            var cursor = entries.listIterator(start);
            int next = start;
            boolean skipped = false;
            for (; next < end && packet.readableBytes() < PAGE_BYTES; next++) {
                var entry = cursor.next();
                try {
                    encode.accept(entry);
                } catch (RuntimeException ex) {
                    if (!skipped) LOG.warn("RT skipped an item that cannot be synchronized", ex);
                    skipped = true;
                    continue;
                }
                int packetBytes = packet.readableBytes();
                // A single valid row may exceed the soft limit, but always fits the packet limit.
                if (packetBytes > 1 && packetBytes + Integer.BYTES + row.readableBytes() > PAGE_BYTES) break;
                packet.writeInt(row.readableBytes());
                packet.writeBytes(row);
            }
            packet.setBoolean(0, next == size);
            sink.accept(bytes(packet));
            return next;
        } finally {
            packet.release();
            row.release();
        }
    }

    private static Consumer<GridInventoryEntry> rowEncoder(RegistryAccess registries, ByteBuf row) {
        // The wrapper type differs between Forge and NeoForge.
        var buffer = RTNetwork.buffer(row, registries);
        return entry -> {
            row.clear();
            buffer.writeVarLong(entry.getSerial());
            var key = entry.getWhat();
            buffer.writeBoolean(key != null);
            if (key != null) AEKey.writeKey(buffer, key);
            buffer.writeVarLong(entry.getStoredAmount());
            buffer.writeBoolean(entry.isCraftable());
        };
    }

    private static byte[] bytes(ByteBuf packet) {
        var data = new byte[packet.readableBytes()];
        packet.readBytes(data);
        return data;
    }

    public static Frame read(RegistryAccess registries, byte[] data) {
        var buffer = Unpooled.wrappedBuffer(data);
        try {
            var entries = new ArrayList<GridInventoryEntry>();
            boolean last = !buffer.isReadable() || buffer.readBoolean();
            boolean complete = true;
            while (buffer.isReadable()) {
                int length = buffer.readableBytes() < Integer.BYTES ? 0 : buffer.readInt();
                if (length < 1 || length > MAX_ROW || length > buffer.readableBytes()) {
                    complete = false;
                    break;
                }
                // A missing third-party key type must never consume bytes from the next row.
                var row = RTNetwork.buffer(buffer.readSlice(length), registries);
                try {
                    long serial = row.readVarLong();
                    boolean hasKey = row.readBoolean();
                    var key = hasKey ? AEKey.readKey(row) : null;
                    if (hasKey && key == null) {
                        complete = false;
                        continue;
                    }
                    long amount = row.readVarLong();
                    boolean craftable = row.readBoolean();
                    if (row.isReadable() || serial <= 0 || serial > Integer.MAX_VALUE || amount < 0) {
                        complete = false;
                        continue;
                    }
                    entries.add(new GridInventoryEntry(serial, key, amount, 0, craftable));
                } catch (RuntimeException error) {
                    if (complete) LOG.warn("RT skipped an unreadable storage key", error);
                    complete = false;
                }
            }
            return new Frame(last, complete, entries);
        } finally {
            buffer.release();
        }
    }
}
