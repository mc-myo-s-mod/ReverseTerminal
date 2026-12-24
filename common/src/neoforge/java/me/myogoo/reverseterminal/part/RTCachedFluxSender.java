package me.myogoo.reverseterminal.part;

import java.util.function.Supplier;

import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import com.glodblock.github.appflux.common.me.energy.EnergyCapCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** NeoForge's AppliedFlux API resolves the neighbor and its opposite face from the cable. */
final class RTCachedFluxSender implements RTFluxExport.Sender {
    @FunctionalInterface
    interface Transfer {
        void send(EnergyCapCache cache, Direction side, IGrid grid, IActionSource source);
    }

    private final Supplier<IGrid> ownGrid;
    private final Transfer transfer;
    private EnergyCapCache cache;
    private ServerLevel cachedLevel;
    private BlockPos cachedCable;

    RTCachedFluxSender(Supplier<IGrid> ownGrid, Transfer transfer) {
        this.ownGrid = ownGrid;
        this.transfer = transfer;
    }

    @Override
    public void send(ServerLevel level, BlockPos cable, Direction direction, BlockEntity target, IGrid grid,
            IActionSource source) {
        if (cache == null || cachedLevel != level || !cable.equals(cachedCable)) {
            cachedLevel = level;
            cachedCable = cable.immutable();
            cache = new EnergyCapCache(level, cachedCable, ownGrid);
        }
        transfer.send(cache, direction, grid, source);
    }
}
