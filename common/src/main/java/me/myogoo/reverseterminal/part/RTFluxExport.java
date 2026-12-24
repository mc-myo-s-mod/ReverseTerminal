package me.myogoo.reverseterminal.part;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Transfer energy using the AppliedFlux handler for the installed loader. */
final class RTFluxExport {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String UNAVAILABLE = "AppliedFlux energy transfer is unavailable for Reverse Terminal";

    interface Sender {
        void send(ServerLevel level, BlockPos cable, Direction direction, BlockEntity target, IGrid grid,
                IActionSource source);
    }

    private final ReverseTerminalPartBase part;
    private final IActionSource source;
    private Sender sender;
    private boolean failed;

    RTFluxExport(ReverseTerminalPartBase part) {
        this.part = part;
        this.source = IActionSource.ofMachine(part);
    }

    void tick(IGrid grid) {
        if (failed || !(part.getLevel() instanceof ServerLevel level)) return;
        var direction = part.getSide();
        if (direction == null) return;
        var cable = part.getBlockEntity().getBlockPos();
        var pos = cable.relative(direction);
        if (!level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ()))) return;
        var target = level.getBlockEntity(pos);
        if (target == null || target.isRemoved()) return;

        try {
            // RTUpgrades.card() has already checked the mod and registry entry.
            if (sender == null) sender = RTFluxPlatform.create(part.getMainNode()::getGrid);
            sender.send(level, cable, direction, target, grid, source);
        } catch (LinkageError | RuntimeException e) {
            failed = true;
            LOG.warn(UNAVAILABLE + " at {}", cable, e);
        }
    }

    void clearCache() {
        sender = null;
        failed = false;
    }
}
