package me.myogoo.reverseterminal.network;

import me.myogoo.reverseterminal.RTStatus;
import net.minecraft.network.FriendlyByteBuf;

/** An independently decodable part of an ME update, or a status notification. */
public record RTUpdate(int menuId, long session, Kind kind, RTStatus status, byte[] data) {
    public static final int MAX_BYTES = 512 * 1024;
    public static final byte FEATURE_PUT_PLAYER_SLOT = 1;
    public enum Kind { OPEN, RESUME, DELTA, CLOSE, MESSAGE, CRAFTING_STATUS }

    // Existing clients ignore OPEN/RESUME data. Existing servers send an empty array.
    public boolean supportsPlayerSlotDeposit() {
        return (kind == Kind.OPEN || kind == Kind.RESUME)
                && data.length > 0 && (data[0] & FEATURE_PUT_PLAYER_SLOT) != 0;
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(menuId);
        buffer.writeLong(session);
        buffer.writeEnum(kind);
        buffer.writeEnum(status);
        buffer.writeByteArray(data);
    }

    public static RTUpdate decode(FriendlyByteBuf buffer) {
        return new RTUpdate(buffer.readVarInt(), buffer.readLong(), buffer.readEnum(Kind.class),
                buffer.readEnum(RTStatus.class), buffer.readByteArray(MAX_BYTES));
    }
}
