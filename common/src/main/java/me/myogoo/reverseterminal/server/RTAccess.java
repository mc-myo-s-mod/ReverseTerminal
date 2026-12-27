package me.myogoo.reverseterminal.server;

import appeng.api.networking.IGrid;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionHost;
import appeng.api.stacks.AEKey;

/** Server-owned access to a single ME network for the lifetime of a host menu. */
abstract class RTAccess {
    abstract Object identity();
    abstract IActionHost actionHost();
    abstract boolean present();
    /** Recheck the live item or part and its network without consuming idle power. */
    abstract IGrid onlineGrid();
    abstract int color();
    abstract boolean minimized();
    abstract void setMinimized(boolean minimized);
    abstract void openCrafting(AEKey key);
    abstract boolean ownsCraftHost(Object host);

    boolean validCraftHost(Object host, IGrid grid) {
        return ownsCraftHost(host) && onlineGrid() == grid;
    }

    boolean availableWhileHidden(IGrid grid) {
        return true;
    }

    IEnergySource energy(IGrid grid) {
        return grid.getEnergyService();
    }

    boolean canAct() {
        return true;
    }

    boolean tickPower(IGrid grid) {
        return true;
    }
}
