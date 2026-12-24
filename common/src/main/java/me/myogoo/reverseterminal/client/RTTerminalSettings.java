package me.myogoo.reverseterminal.client;

import java.util.ArrayList;
import java.util.List;

import appeng.core.AEConfig;
import appeng.core.localization.GuiText;
import me.myogoo.reverseterminal.client.RTToolbar.Option;
import net.minecraft.network.chat.Component;

import static me.myogoo.reverseterminal.client.RTToolbar.tr;

/** The host is a machine menu. Only AE2's client config owns these preferences. */
final class RTTerminalSettings {
    private RTTerminalSettings() {}

    static int maxRows() {
        return Math.max(RTPanelConfig.MIN_ROWS, AEConfig.instance().getTerminalStyle().getRows(RTPanelConfig.current().maxRows()));
    }

    static boolean externalSearch() {
        return AEConfig.instance().isUseExternalSearch() && RTViewerSearch.current() != null;
    }

    static RTViewerSearch linkedViewer() {
        var config = AEConfig.instance();
        return config.isUseExternalSearch() || config.isSyncWithExternalSearch() ? RTViewerSearch.current() : null;
    }

    static List<Option> options() {
        var config = AEConfig.instance();
        var options = new ArrayList<Option>();
        boolean external = externalSearch();
        if (!external) {
            options.add(setting("remember", GuiText.SearchSettingsRememberSearch.text(),
                    config.isRememberLastSearch(), () -> config.setRememberLastSearch(!config.isRememberLastSearch())));
        }
        if (RTViewerSearch.current() != null) {
            var viewer = Component.literal(RTViewerSearch.name());
            options.add(setting("external", GuiText.SearchSettingsUseExternalSearch.text(viewer),
                    external, () -> config.setUseExternalSearch(!external)));
            if (external) {
                options.add(setting("clear_external", GuiText.SearchSettingsClearExternal.text(viewer),
                        config.isClearExternalSearchOnOpen(),
                        () -> config.setClearExternalSearchOnOpen(!config.isClearExternalSearchOnOpen())));
            } else {
                options.add(setting("sync", GuiText.SearchSettingsSyncWithExternal.text(viewer),
                        config.isSyncWithExternalSearch(),
                        () -> config.setSyncWithExternalSearch(!config.isSyncWithExternalSearch())));
            }
        }
        // These preferences apply to AE2's wireless and pinned-row features.
        options.add(setting("notify", GuiText.TerminalSettingsNotifyForFinishedJobs.text(),
                config.isNotifyForFinishedCraftingJobs(),
                () -> config.setNotifyForFinishedCraftingJobs(!config.isNotifyForFinishedCraftingJobs())));
        options.add(setting("pin", GuiText.TerminalSettingsPinAutoCraftedItems.text(),
                config.isPinAutoCraftedItems(), () -> config.setPinAutoCraftedItems(!config.isPinAutoCraftedItems())));
        return options;
    }

    private static Option setting(String caption, Component tooltip, boolean value, Runnable change) {
        return new Option(tr(caption), tooltip, change, value, true);
    }
}
