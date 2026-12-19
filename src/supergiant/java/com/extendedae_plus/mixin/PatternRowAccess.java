package com.extendedae_plus.mixin;

import ae2.client.gui.me.patternaccess.PatternContainerEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "ae2.client.gui.me.patternaccess.PatternAccessDisplaySupport$SlotsRow", remap = false)
public interface PatternRowAccess {
    @Accessor("container")
    PatternContainerEntry eaep$container();

    @Accessor("offset")
    int eaep$offset();

    @Accessor("slots")
    int eaep$slots();
}
