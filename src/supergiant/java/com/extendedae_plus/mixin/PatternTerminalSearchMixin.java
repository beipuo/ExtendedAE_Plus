package com.extendedae_plus.mixin;

import ae2.api.stacks.GenericStack;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.spongepowered.asm.mixin.Shadow;
import ae2.client.gui.me.patternaccess.PatternContainerEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashSet;
import java.util.Locale;

@Mixin(targets = "ae2.client.gui.me.patternaccess.PatternAccessDisplaySupport", remap = false)
public abstract class PatternTerminalSearchMixin {
    @Shadow @org.spongepowered.asm.mixin.Final private ObjectArrayList<?> rows;
    @Inject(method = "appendStackName", at = @At("RETURN"))
    private static void eaep$appendMod(StringBuilder text, GenericStack stack, CallbackInfo info) {
        if (stack != null && stack.what() != null) {
            text.append('@').append(stack.what().getModId().toLowerCase(Locale.ROOT)).append('\n');
        }
    }

    @Redirect(method = {"stackMatchesInputFilter", "stackMatchesOutputFilter"},
            at = @At(value = "INVOKE", target = "Ljava/lang/String;contains(Ljava/lang/CharSequence;)Z"))
    private boolean eaep$matches(String text, CharSequence query) {
        String filter = query.toString();
        return text.lines().anyMatch(line -> filter.startsWith("@")
                ? line.startsWith(filter) : !line.startsWith("@") && line.contains(filter));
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
