package com.extendedae_plus.mixin;

import ae2.api.stacks.AEKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.function.Predicate;

@Mixin(targets = "ae2.parts.automation.special.ODExpressionParser", remap = false)
public interface OreFilterAccess {
    @Invoker("compile")
    static Predicate<AEKey> compile(String expression, boolean whitelist) {
        throw new AssertionError();
    }
}
