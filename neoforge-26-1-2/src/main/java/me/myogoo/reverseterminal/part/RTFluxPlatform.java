package me.myogoo.reverseterminal.part;

import java.util.function.Supplier;

import appeng.api.networking.IGrid;
import com.glodblock.github.appflux.common.me.energy.UniversalEnergyHandler;

final class RTFluxPlatform {
    private RTFluxPlatform() {}

    static RTFluxExport.Sender create(Supplier<IGrid> ownGrid) {
        return new RTCachedFluxSender(ownGrid, (cache, side, grid, source) ->
                UniversalEnergyHandler.send(cache, side, grid.getStorageService(), source));
    }
}
