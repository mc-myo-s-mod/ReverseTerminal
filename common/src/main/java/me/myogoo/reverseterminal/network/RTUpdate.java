package me.myogoo.reverseterminal.network;

import java.nio.ByteBuffer;

import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;

/** An independently decodable part of an ME update. */
public record RTUpdate(int menuId, long session, Kind kind, byte[] data) {
    public static final int MAX_BYTES = 512 * 1024;
    public static final byte FEATURE_PUT_PLAYER_SLOT = 1;
    private static final byte PRIMARY = 2;
    private static final byte MINIMIZED = 4;
    private static final byte WIRELESS = 8;
    private static final byte INITIAL_PANEL = 16;
    private static final byte FEATURE_TAKE_OR_CRAFT = 32;
    public static final int FIRST_WIRELESS = 6;
    public static final int MAX_ROUTE = Byte.MAX_VALUE;
    private static final int COLOR_BYTES = 3;
    private static final int OPEN_BYTES = 2 + COLOR_BYTES;
    private static final int RESUME_BYTES = OPEN_BYTES + Long.BYTES;

    public enum Kind { OPEN, RESUME, DELTA, CLOSE, CRAFTING_STATUS, COLOR, PLAYER_SLOTS, SNAPSHOT_BEGIN }

    public static RTUpdate snapshotBegin(int menuId, long token, int viewId) {
        return new RTUpdate(menuId, token, Kind.SNAPSHOT_BEGIN, ByteBuffer.allocate(Integer.BYTES).putInt(viewId).array());
    }

    public int viewId() {
        return kind == Kind.SNAPSHOT_BEGIN && data.length == Integer.BYTES ? ByteBuffer.wrap(data).getInt() : 0;
    }

    public static RTUpdate opening(int menuId, long token, Direction side, int color, boolean primary,
            boolean minimized, long previous) {
        return opening(menuId, token, side.ordinal(), color, primary, minimized, previous);
    }

    public static RTUpdate opening(int menuId, long token, int route, int color, boolean primary,
            boolean minimized, long previous) {
        return opening(menuId, token, route, color, primary, minimized, previous, false);
    }

    public static RTUpdate opening(int menuId, long token, int route, int color, boolean primary,
            boolean minimized, long previous, boolean initialPanel) {
        if (route < 0 || route > MAX_ROUTE) throw new IllegalArgumentException("Invalid terminal route");
        var info = ByteBuffer.allocate(previous == 0 ? OPEN_BYTES : RESUME_BYTES);
        info.put((byte) (FEATURE_PUT_PLAYER_SLOT | FEATURE_TAKE_OR_CRAFT
                | (primary ? PRIMARY : 0) | (minimized ? MINIMIZED : 0)
                | (route >= FIRST_WIRELESS ? WIRELESS : 0) | (initialPanel ? INITIAL_PANEL : 0)));
        info.put((byte) route);
        info.put(colorData(color));
        if (previous != 0) info.putLong(previous);
        return new RTUpdate(menuId, token, previous == 0 ? Kind.OPEN : Kind.RESUME, info.array());
    }

    public static byte[] colorData(int rgb) {
        return new byte[]{ (byte) (rgb >>> 16), (byte) (rgb >>> 8), (byte) rgb };
    }

    public boolean supportsPlayerSlotDeposit() {
        return (kind == Kind.OPEN || kind == Kind.RESUME)
                && data.length > 0 && (data[0] & FEATURE_PUT_PLAYER_SLOT) != 0;
    }

    public boolean supportsTakeOrCraft() {
        return validOpening() && (data[0] & FEATURE_TAKE_OR_CRAFT) != 0;
    }

    public int side() {
        if (!validOpening() || data[1] < 0) return -1;
        boolean wireless = (data[0] & WIRELESS) != 0;
        return wireless == (data[1] >= FIRST_WIRELESS) ? data[1] : -1;
    }

    public int cableColor() {
        int offset;
        if (kind == Kind.COLOR && data.length == COLOR_BYTES) offset = 0;
        else if (validOpening()) offset = 2;
        else return 0xffffff;
        return Byte.toUnsignedInt(data[offset]) << 16
                | Byte.toUnsignedInt(data[offset + 1]) << 8
                | Byte.toUnsignedInt(data[offset + 2]);
    }

    public boolean primary() {
        return validOpening() && (data[0] & PRIMARY) != 0;
    }

    /** Reconnects and late discoveries must not reset the host screen's recipe-viewer search. */
    public boolean initialPanel() {
        return kind == Kind.OPEN && validOpening() && (data[0] & INITIAL_PANEL) != 0;
    }

    public boolean minimized() {
        return validOpening() && (data[0] & MINIMIZED) != 0;
    }

    public long previousSession() {
        return kind == Kind.RESUME && validOpening() ? ByteBuffer.wrap(data).getLong(OPEN_BYTES) : 0;
    }

    private boolean validOpening() {
        return kind == Kind.OPEN && data.length == OPEN_BYTES
                || kind == Kind.RESUME && data.length == RESUME_BYTES;
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(menuId);
        buffer.writeLong(session);
        buffer.writeEnum(kind);
        buffer.writeByteArray(data);
    }

    public static RTUpdate decode(FriendlyByteBuf buffer) {
        return new RTUpdate(buffer.readVarInt(), buffer.readLong(), buffer.readEnum(Kind.class),
                buffer.readByteArray(MAX_BYTES));
    }
}
