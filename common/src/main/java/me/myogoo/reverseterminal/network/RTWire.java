package me.myogoo.reverseterminal.network;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import appeng.api.stacks.AEKey;
import appeng.menu.me.common.GridInventoryEntry;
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

    public record Frame(boolean last, boolean complete, List<GridInventoryEntry> entries) {}

    private RTWire() {}

    public static boolean write(RegistryAccess registries, Iterable<GridInventoryEntry> entries,
            Consumer<byte[]> sink) {
        var row = RTNetwork.buffer(Unpooled.buffer(128, MAX_ROW), registries);
        var packet = Unpooled.buffer(2048, RTUpdate.MAX_BYTES);
        boolean complete = true;
        try {
            packet.writeBoolean(false); // continuation, flipped on the final chunk
            for (var entry : entries) {
                row.clear();
                try {
                    row.writeVarLong(entry.getSerial());
                    row.writeBoolean(entry.getWhat() != null);
                    if (entry.getWhat() != null) AEKey.writeKey(row, entry.getWhat());
                    row.writeVarLong(entry.getStoredAmount());
                    row.writeBoolean(entry.isCraftable());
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

    private static byte[] bytes(io.netty.buffer.ByteBuf packet) {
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
