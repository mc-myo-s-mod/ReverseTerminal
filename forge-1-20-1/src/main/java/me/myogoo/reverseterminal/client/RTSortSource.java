package me.myogoo.reverseterminal.client;

import appeng.api.config.SortDir;
import appeng.api.config.SortOrder;
import appeng.api.config.ViewItems;
import appeng.client.gui.widgets.ISortSource;
import me.myogoo.reverseterminal.network.RTNetwork;
import me.myogoo.reverseterminal.network.RTRequest;
import appeng.api.config.TypeFilter;

final class RTSortSource implements ISortSource {
    static final RTSortSource INSTANCE = new RTSortSource();
    private SortOrder sortBy = SortOrder.NAME;
    private SortDir direction = SortDir.ASCENDING;
    private ViewItems view = ViewItems.ALL;
    private TypeFilter typeFilter = TypeFilter.ALL;

    private RTSortSource() {}

    @Override public SortOrder getSortBy() { return sortBy; }
    @Override public SortDir getSortDir() { return direction; }
    @Override public ViewItems getSortDisplay() { return view; }
    @Override public TypeFilter getTypeFilter() { return typeFilter; }

    void setOrder(SortOrder sortBy) { this.sortBy = sortBy; }
    void setDirection(SortDir direction) { this.direction = direction; }
    void setView(ViewItems view) { this.view = view; }
    void setTypeFilter(TypeFilter typeFilter) { this.typeFilter = typeFilter; }

    static void send(RTRequest request) {
        RTNetwork.sendToServer(request);
    }
}
