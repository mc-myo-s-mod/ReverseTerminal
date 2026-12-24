package me.myogoo.reverseterminal.client;

import java.nio.file.Path;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;

import static me.myogoo.reverseterminal.client.RTPanelConfig.DEFAULT;
import static me.myogoo.reverseterminal.client.RTPanelConfig.MAX_DIMENSION;
import static me.myogoo.reverseterminal.client.RTPanelConfig.MIN_COLUMNS;
import static me.myogoo.reverseterminal.client.RTPanelConfig.MIN_ROWS;

/** Loader adapter with no client runtime dependencies during mod construction. */
public final class RTPanelConfigPlatform {
    private static final ForgeConfigSpec.BooleanValue RESIZABLE;
    private static final ForgeConfigSpec.IntValue MIN_COLUMNS_VALUE;
    private static final ForgeConfigSpec.IntValue MIN_ROWS_VALUE;
    private static final ForgeConfigSpec.IntValue MAX_COLUMNS_VALUE;
    private static final ForgeConfigSpec.IntValue MAX_ROWS_VALUE;
    private static final ForgeConfigSpec SPEC;

    static {
        var builder = new ForgeConfigSpec.Builder().push("panel");
        RESIZABLE = builder.comment("Enable the resize grip for the Reverse Terminal floating panel.")
                .define("resizable", DEFAULT.resizable());
        MIN_COLUMNS_VALUE = builder.comment("Minimum full grid width in slots. At most maxColumns.")
                .defineInRange("minColumns", DEFAULT.minColumns(), MIN_COLUMNS, MAX_DIMENSION);
        MIN_ROWS_VALUE = builder.comment("Minimum full grid height in slots. At most maxRows and AE2's terminal style.")
                .defineInRange("minRows", DEFAULT.minRows(), MIN_ROWS, MAX_DIMENSION);
        MAX_COLUMNS_VALUE = builder.comment("Maximum grid width in slots.")
                .defineInRange("maxColumns", DEFAULT.maxColumns(), MIN_COLUMNS, MAX_DIMENSION);
        MAX_ROWS_VALUE = builder.comment("Maximum grid height in slots. AE2's style can impose a lower limit.")
                .defineInRange("maxRows", DEFAULT.maxRows(), MIN_ROWS, MAX_DIMENSION);
        builder.pop();
        SPEC = builder.build();
    }

    private RTPanelConfigPlatform() {}

    public static void register(FMLJavaModLoadingContext container) {
        container.registerConfig(ModConfig.Type.CLIENT, SPEC, "reverseterminal-client.toml");
    }

    static RTPanelConfig current() {
        if (!SPEC.isLoaded()) return DEFAULT;
        return new RTPanelConfig(RESIZABLE.get(), MIN_COLUMNS_VALUE.get(), MIN_ROWS_VALUE.get(),
                MAX_COLUMNS_VALUE.get(), MAX_ROWS_VALUE.get());
    }

    static Path configDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }
}
