package me.myogoo.reverseterminal.part;

import java.util.function.Supplier;

import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import com.glodblock.github.appflux.common.me.energy.EnergyHandler;
import com.glodblock.github.appflux.util.AFUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

final class RTFluxPlatform {
    private RTFluxPlatform() {}

    static RTFluxExport.Sender create(Supplier<IGrid> ownGrid) {
        return AppliedFlux::send;
    }

    /** Loaded only after the optional mod and card are present. */
    private static final class AppliedFlux {
        private static void send(ServerLevel level, BlockPos cable, Direction direction, BlockEntity target, IGrid grid,
                IActionSource source) {
            var face = direction.getOpposite();
            if (AFUtil.getGrid(target, face) == grid || !AFUtil.isWhiteListTE(target, face)) return;
            // A receiver can be changed or rotated without removing the part.
            EnergyHandler.getHandler(target, face).send(grid.getStorageService(), source);
        }
    }
}
