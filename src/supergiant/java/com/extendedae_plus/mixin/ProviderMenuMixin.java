package com.extendedae_plus.mixin;

import ae2.container.guisync.GuiSync;
import ae2.container.implementations.AbstractPatternInventoryContainer;
import ae2.container.implementations.ContainerPatternProvider;
import ae2.helpers.patternprovider.PatternContainer;
import net.minecraft.entity.player.InventoryPlayer;
import com.extendedae_plus.provider.BatchSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ContainerPatternProvider.class, remap = false)
public abstract class ProviderMenuMixin extends AbstractPatternInventoryContainer implements BatchSettings.View {
    @Unique private static final String EAEP_TOGGLE = "extendedae_plus:toggle_batch";
    @Unique private static final String EAEP_LIMIT = "extendedae_plus:batch_limit";

    protected ProviderMenuMixin(InventoryPlayer inventory, PatternContainer host) {
        super(inventory, host);
    }

    // Keep the original menu and AE2S remote return context alive while editing.
    @Inject(method = "<init>", at = @At("RETURN"))
    private void eaep$registerActions(CallbackInfo ci) {
        registerClientAction(EAEP_TOGGLE, () -> eaep$change(null));
        registerClientAction(EAEP_LIMIT, Integer.class, 10, limit -> {
            if (limit != null && limit >= 0) eaep$change(limit);
        });
    }

    @Unique
    private void eaep$change(Integer limit) {
        var menu = (ContainerPatternProvider) (Object) this;
        var player = menu.getPlayer();
        if (menu.isClientSide() || player.openContainer != menu || player.isSpectator()
                || !menu.canInteractWith(player) || menu.getHost().isReadOnly()) return;
        var logic = menu.getLogic();
        var old = BatchSettings.get(logic);
        var next = limit == null ? new BatchSettings(!old.enabled(), old.inputLimit())
                : new BatchSettings(old.enabled(), limit);
        next.apply(logic);
        menu.broadcastChanges();
    }

    @Override public void eaep$toggle() { sendClientAction(EAEP_TOGGLE); }
    @Override public void eaep$setLimit(int limit) { sendClientAction(EAEP_LIMIT, limit); }

    @Unique @GuiSync(2130) public boolean eaep$batchEnabled;
    @Unique @GuiSync(2131) public int eaep$inputLimit;

    @Inject(method = "broadcastChanges", at = @At("HEAD"))
    private void eaep$sync(CallbackInfo ci) {
        var menu = (ContainerPatternProvider) (Object) this;
        if (!menu.isClientSide()) {
            var batch = BatchSettings.get(menu.getLogic());
            eaep$batchEnabled = batch.enabled();
            eaep$inputLimit = batch.inputLimit();
        }
    }

    @Override
    public BatchSettings eaep$settings() {
        return new BatchSettings(eaep$batchEnabled, eaep$inputLimit);
    }
}
