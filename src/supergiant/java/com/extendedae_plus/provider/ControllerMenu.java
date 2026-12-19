package com.extendedae_plus.provider;

import ae2.api.config.BlockingMode;
import ae2.api.config.PatternProviderBlockingType;
import ae2.api.config.Settings;
import com.extendedae_plus.menu.DeviceMenu;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

public final class ControllerMenu extends DeviceMenu<ControllerTile> {
    public static final int BLOCKING = 0, SMART = 1, BATCH = 2, ALL_ON = 3, ALL_OFF = 4, LIMIT = 5, STRONG = 6;
    private NBTTagCompound summary;
    private long nextRefresh;

    public ControllerMenu(EntityPlayer player, ControllerTile tile) {
        super(player, tile);
    }

    @Override
    protected void describe(NBTTagCompound data) {
        long time = tile.getWorld().getTotalWorldTime();
        if (summary == null || time >= nextRefresh) {
            nextRefresh = time + 20;
            summary = new NBTTagCompound();
            var providers = tile.providers();
            int blocking = 0, smart = 0, batch = 0, strong = 0;
            int limit = -1;
            for (var logic : providers) {
                var config = logic.getConfigManager();
                var mode = config.getSetting(Settings.BLOCKING_MODE);
                if (mode != BlockingMode.NO) blocking++;
                if (mode == BlockingMode.STRONG) strong++;
                if (config.getSetting(Settings.PATTERN_PROVIDER_BLOCKING_TYPE) == PatternProviderBlockingType.SMART) smart++;
                var settings = BatchSettings.get(logic);
                if (settings.enabled()) batch++;
                if (limit == -1) limit = settings.inputLimit();
                else if (limit != settings.inputLimit()) limit = -2;
            }
            summary.setBoolean("active", tile.getMainNode().isActive());
            summary.setInteger("providers", providers.size());
            summary.setInteger("blocking", blocking);
            summary.setInteger("strong", strong);
            summary.setInteger("smart", smart);
            summary.setInteger("batch", batch);
            summary.setInteger("limit", limit);
        }
        data.merge(summary);
    }

    @Override
    public void apply(int action, NBTTagCompound data) {
        if (action < BLOCKING || action > STRONG || action == LIMIT && (!data.hasKey("limit", 3) || data.getInteger("limit") < 0)) return;
        for (var logic : tile.providers()) {
            var config = logic.getConfigManager();
            var mode = config.getSetting(Settings.BLOCKING_MODE);
            var type = config.getSetting(Settings.PATTERN_PROVIDER_BLOCKING_TYPE);
            var batch = BatchSettings.get(logic);
            switch (action) {
                case BLOCKING -> config.putSetting(Settings.BLOCKING_MODE, mode == BlockingMode.NO ? BlockingMode.YES : BlockingMode.NO);
                case STRONG -> config.putSetting(Settings.BLOCKING_MODE, mode == BlockingMode.STRONG ? BlockingMode.YES : BlockingMode.STRONG);
                case SMART -> config.putSetting(Settings.PATTERN_PROVIDER_BLOCKING_TYPE,
                        type == PatternProviderBlockingType.SMART ? PatternProviderBlockingType.NORMAL : PatternProviderBlockingType.SMART);
                case BATCH -> new BatchSettings(!batch.enabled(), batch.inputLimit()).apply(logic);
                case ALL_ON, ALL_OFF -> {
                    boolean enabled = action == ALL_ON;
                    config.putSetting(Settings.BLOCKING_MODE, enabled ? BlockingMode.YES : BlockingMode.NO);
                    config.putSetting(Settings.PATTERN_PROVIDER_BLOCKING_TYPE,
                            enabled ? PatternProviderBlockingType.SMART : PatternProviderBlockingType.NORMAL);
                    new BatchSettings(enabled, batch.inputLimit()).apply(logic);
                }
                case LIMIT -> new BatchSettings(batch.enabled(), data.getInteger("limit")).apply(logic);
            }
            logic.saveChanges();
        }
        summary = null;
    }
}
