package com.extendedae_plus;

import net.minecraftforge.common.config.Config;

@Config(modid = ExtendedAEPlus.ID)
public final class PlusConfig {
    @Config.Comment("Allow links between dimensions. When enabled, numeric channels also have unlimited range.")
    public static boolean wirelessCrossDimEnable = true;

    @Config.RangeDouble(min = 0, max = 60000000)
    public static double wirelessMaxRange = 256;

    @Config.RangeDouble(min = 0)
    public static double wirelessTransceiverIdlePower = 100;

    @Config.Comment("Default maximum operations per merged dispatch. Zero leaves the native limit in place.")
    @Config.RangeInt(min = 0)
    public static int smartScalingMaxMultiplier = 0;

    public static boolean providerRoundRobinEnable = true;
    public static boolean smartDoublingEnabled = true;
    @Config.Comment("Default for new players. Upload freshly encoded patterns when one eligible name matches.")
    public static boolean uniqueProviderAutoUploadEnable = true;

    private PlusConfig() {}
}
