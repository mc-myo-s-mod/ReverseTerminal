package me.myogoo.reverseterminal.client;

import appeng.api.config.SortDir;
import appeng.api.config.SortOrder;
import appeng.api.config.ViewItems;
import appeng.client.gui.widgets.ISortSource;
import me.myogoo.reverseterminal.network.RTNetwork;
import me.myogoo.reverseterminal.network.RTRequest;
import java.util.Set;

import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;

final class RTSortSource implements ISortSource {
    static final RTSortSource INSTANCE = new RTSortSource();
    private SortOrder sortBy = SortOrder.NAME;
    private SortDir direction = SortDir.ASCENDING;
    private ViewItems view = ViewItems.ALL;
    private Set<AEKeyType> keyTypes;

    private RTSortSource() {}

    @Override public SortOrder getSortBy() { return sortBy; }
    @Override public SortDir getSortDir() { return direction; }
    @Override public ViewItems getSortDisplay() { return view; }
    @Override public Set<AEKeyType> getSortKeyTypes() { return keyTypes == null ? AEKeyTypes.getAll() : keyTypes; }

    void setOrder(SortOrder sortBy) { this.sortBy = sortBy; }
    void setDirection(SortDir direction) { this.direction = direction; }
    void setView(ViewItems view) { this.view = view; }
    void setKeyTypes(Set<AEKeyType> keys) { this.keyTypes = Set.copyOf(keys); }

    static void send(RTRequest request) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null) connection.send(new ServerboundCustomPayloadPacket(new RTNetwork.Request(request)));
    }
}
