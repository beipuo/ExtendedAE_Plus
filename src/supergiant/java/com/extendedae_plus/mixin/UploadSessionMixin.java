package com.extendedae_plus.mixin;

import ae2.container.me.patternencode.ProviderDirectoryPage;
import ae2.container.me.patternencode.ProviderSelectionSession;
import ae2.container.me.patternencode.ProviderSelectionSession.Host;
import ae2.core.worlddata.PatternProviderMappingData;
import ae2.me.service.ActivePatternProviderDirectory;
import ae2.me.service.ActivePatternProviderDirectory.ProviderDescriptor;
import com.extendedae_plus.upload.ProviderGroups;
import com.extendedae_plus.upload.RecipeAliases;
import com.extendedae_plus.upload.UploadPreferences;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

@Mixin(value = ProviderSelectionSession.class, remap = false)
public abstract class UploadSessionMixin implements UploadPreferences.Directory {
    @Shadow @Final private Host host;
    @Shadow private long directoryRevision;
    @Shadow private boolean closed;
    @Shadow private boolean allowAction(String action) { throw new AssertionError(); }
    @Shadow private void refreshDirectory(boolean force, boolean scheduled) { throw new AssertionError(); }
    @Unique private final ProviderGroups eaep$groups = new ProviderGroups();
    @Unique private UploadPreferences eaep$preferences;

    @Inject(method = {"replaceDirectoryEntries", "close", "updateDisconnectedDirectory"}, at = @At("HEAD"))
    private void eaep$clear(CallbackInfo ci) {
        eaep$groups.clearPageIds();
    }

    @Override
    public UploadPreferences eaep$preferences() {
        if (eaep$preferences == null) eaep$preferences = new UploadPreferences(host.getPlayer());
        return eaep$preferences;
    }

    @Override
    public void eaep$change(int action, NBTTagCompound data) {
        if (closed || !allowAction("eaep-settings") || host.requireProviderSelectionGrid() == null) return;
        if (!data.hasKey("revision", 4) || data.getLong("revision") != directoryRevision) return;
        String name = null;
        if (action == UploadPreferences.PIN) {
            if (!data.hasKey("id", 4)) return;
            name = eaep$groups.nameOf(data.getLong("id"));
            if (name == null) return;
        }
        eaep$preferences().change(host.getPlayer(), action, name);
        if (action != UploadPreferences.AUTO) refreshDirectory(true, false);
    }

    @Unique private ae2.container.me.patternencode.PatternProviderUploadService.ProcessingPatternUploadPreparation eaep$boundUpload;

    @Inject(method = "bindAndUploadProcessingPatternToProvider", at = @At("HEAD"))
    private void eaep$startBoundUpload(CallbackInfo info) {
        eaep$boundUpload = null;
    }

    @Redirect(method = "bindAndUploadProcessingPatternToProvider",
            at = @At(value = "INVOKE", target = "Lae2/container/me/patternencode/PatternProviderUploadService$ProcessingPatternUploadPreparation;commit()Z"))
    private boolean eaep$captureBoundUpload(ae2.container.me.patternencode.PatternProviderUploadService.ProcessingPatternUploadPreparation upload) {
        if (!upload.commit()) return false;
        eaep$boundUpload = upload;
        return true;
    }

    @Inject(method = "bindAndUploadProcessingPatternToProvider",
            at = @At(value = "INVOKE", shift = At.Shift.AFTER,
                    target = "Lae2/container/me/patternencode/ProviderSelectionSession$Host;boundUploadComplete()V"))
    private void eaep$rememberBoundUpload(CallbackInfo info) {
        if (eaep$boundUpload != null) {
            com.extendedae_plus.upload.UploadUndo.remember(host.getPlayer(), eaep$boundUpload);
        }
    }

    @Inject(method = "bindAndUploadProcessingPatternToProvider", at = @At("RETURN"))
    private void eaep$clearBoundUpload(CallbackInfo info) {
        eaep$boundUpload = null;
    }

    @Redirect(method = "collectDirectoryEntries", at = @At(value = "INVOKE",
            target = "Lae2/container/me/patternencode/ProviderSelectionSession$Host;selectableProviders(Lae2/me/service/ActivePatternProviderDirectory;Z)Ljava/util/List;"))
    private List<ProviderDescriptor> eaep$collect(Host host, ActivePatternProviderDirectory directory, boolean assemblers) {
        return eaep$groups.collect(host, directory, assemblers, eaep$preferences());
    }

    @Redirect(method = "requestProviderDirectoryPage", at = @At(value = "INVOKE",
            target = "Lae2/me/service/ActivePatternProviderDirectory;matchesDirectoryQuery(Lae2/me/service/ActivePatternProviderDirectory$ProviderDescriptor;Lae2/core/worlddata/PatternProviderMappingData;Ljava/lang/String;)Z"))
    private boolean eaep$matches(ProviderDescriptor row, PatternProviderMappingData data, String query) {
        return eaep$groups.matches(row, data, query);
    }

    @Redirect(method = "requestProviderDirectoryPage", at = @At(value = "INVOKE",
            target = "Lae2/me/service/ActivePatternProviderDirectory;createDirectoryPageEntry(JLae2/me/service/ActivePatternProviderDirectory$ProviderDescriptor;Lae2/core/worlddata/PatternProviderMappingData;Ljava/lang/String;)Lae2/container/me/patternencode/ProviderDirectoryPage$Entry;"))
    private ProviderDirectoryPage.Entry eaep$pageEntry(long id, ProviderDescriptor row, PatternProviderMappingData data, String query) {
        eaep$groups.remember(id, row);
        return ActivePatternProviderDirectory.createDirectoryPageEntry(id, row, data, query);
    }

    @ModifyVariable(method = "open(Ljava/lang/String;Ljava/lang/String;Z)V", at = @At("HEAD"), argsOnly = true, index = 1)
    private String eaep$search(String search, String initial, String mapping, boolean assembler) {
        return search == null || search.isEmpty() ? RecipeAliases.alias(assembler ? "crafting" : mapping) : search;
    }
}
