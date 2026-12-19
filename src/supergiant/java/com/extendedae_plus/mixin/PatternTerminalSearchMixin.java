package com.extendedae_plus.mixin;

import ae2.api.crafting.PatternDetailsHelper;
import ae2.api.stacks.GenericStack;
import ae2.client.gui.me.patternaccess.PatternContainerEntry;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashSet;
import java.util.Locale;
import java.util.function.Supplier;

@Mixin(targets = "ae2.client.gui.me.patternaccess.PatternAccessDisplaySupport", remap = false)
public abstract class PatternTerminalSearchMixin {
    @Shadow @Final private ObjectArrayList<?> rows;
    @Shadow @Final private Supplier<World> worldSupplier;

    // JE Characters rewrites String.contains before CleanMix applies this mixin.
    // Leave plain searches and AE2's display-name cache entirely to the terminal.
    @Inject(method = "stackMatchesInputFilter", at = @At("HEAD"), cancellable = true)
    private void eaep$inputMod(ItemStack stack, String filter, CallbackInfoReturnable<Boolean> result) {
        if (filter.startsWith("@")) result.setReturnValue(eaep$matchesMod(stack, filter.substring(1), true));
    }

    @Inject(method = "stackMatchesOutputFilter", at = @At("HEAD"), cancellable = true)
    private void eaep$outputMod(ItemStack stack, String filter, CallbackInfoReturnable<Boolean> result) {
        if (filter.startsWith("@")) result.setReturnValue(eaep$matchesMod(stack, filter.substring(1), false));
    }

    @Unique
    private boolean eaep$matchesMod(ItemStack stack, String prefix, boolean inputs) {
        if (stack.isEmpty()) return false;
        var pattern = PatternDetailsHelper.decodePattern(stack, worldSupplier.get());
        if (pattern == null) return false;
        if (inputs) {
            for (var input : pattern.getInputs()) {
                for (var option : input.possibleInputs()) {
                    if (eaep$hasPrefix(option, prefix)) return true;
                }
            }
        } else {
            for (var output : pattern.getOutputs()) {
                if (eaep$hasPrefix(output, prefix)) return true;
            }
        }
        return false;
    }

    @Unique
    private static boolean eaep$hasPrefix(GenericStack stack, String prefix) {
        return stack != null && stack.what() != null
                && stack.what().getModId().toLowerCase(Locale.ROOT).startsWith(prefix);
    }

    @Inject(method = "refreshList", at = @At("RETURN"))
    private void eaep$foldRows(String group, String input, String output, CallbackInfo info) {
        if (!com.extendedae_plus.client.PatternShortcuts.foldEmptyRows()) return;
        var retainedEmpty = new HashSet<PatternContainerEntry>();
        rows.removeIf(row -> {
            if (!(row instanceof PatternRowAccess slots)) return false;
            for (int column = 0; column < slots.eaep$slots(); column++) {
                if (!slots.eaep$container().getInventory().getStackInSlot(slots.eaep$offset() + column).isEmpty()) return false;
            }
            return !retainedEmpty.add(slots.eaep$container());
        });
    }
}
