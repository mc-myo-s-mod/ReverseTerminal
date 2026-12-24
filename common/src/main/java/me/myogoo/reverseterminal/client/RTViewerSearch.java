package me.myogoo.reverseterminal.client;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import appeng.integration.abstraction.ItemListMod;

/** Prefer the viewer AE2 selected, including in packs running more than one viewer. */
public record RTViewerSearch(Supplier<String> read, Consumer<String> write, BooleanSupplier focused) {
    private static final RTViewerSearch AE2 = new RTViewerSearch(ItemListMod::getSearchText,
            ItemListMod::setSearchText, ItemListMod::hasSearchFocus);
    private static volatile RTViewerSearch jei;

    // AE2 19.2.17 has no JEI adapter. Bind only while JEI's runtime is available.
    public static void setJei(RTViewerSearch viewer) {
        jei = viewer;
    }

    static RTViewerSearch current() {
        return ItemListMod.isEnabled() ? AE2 : jei;
    }

    static String name() {
        return ItemListMod.isEnabled() ? ItemListMod.getShortName() : "JEI";
    }
}
