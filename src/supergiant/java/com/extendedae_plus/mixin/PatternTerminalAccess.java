package com.extendedae_plus.mixin;

import ae2.client.gui.me.patternaccess.AbstractPatternAccessTerm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = AbstractPatternAccessTerm.class, remap = false)
public interface PatternTerminalAccess {
    @Invoker("refreshList")
    void eaep$refreshLayout();
}
