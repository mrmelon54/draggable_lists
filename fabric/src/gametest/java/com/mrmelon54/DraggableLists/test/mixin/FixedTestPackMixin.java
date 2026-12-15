package com.mrmelon54.DraggableLists.test.mixin;

import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla 26.4 has no fixed position client packs, only mods add them. This marks one test pack as fixed at the
 * top, so the test can drag other packs against it.
 */
@Mixin(Pack.class)
public abstract class FixedTestPackMixin {
    @Unique
    private static final String FIXED_PACK_ID = "file/dl_fixed_pack";
    @Unique
    private static final PackSelectionConfig FIXED_TOP = new PackSelectionConfig(false, Pack.Position.TOP, true);

    @Shadow
    public abstract String getId();

    @Inject(method = "selectionConfig", at = @At("HEAD"), cancellable = true)
    private void draggableListsTest$fixedSelectionConfig(CallbackInfoReturnable<PackSelectionConfig> cir) {
        if (getId().equals(FIXED_PACK_ID)) cir.setReturnValue(FIXED_TOP);
    }

    @Inject(method = "isFixedPosition", at = @At("HEAD"), cancellable = true)
    private void draggableListsTest$fixedPosition(CallbackInfoReturnable<Boolean> cir) {
        if (getId().equals(FIXED_PACK_ID)) cir.setReturnValue(true);
    }

    @Inject(method = "getDefaultPosition", at = @At("HEAD"), cancellable = true)
    private void draggableListsTest$defaultPosition(CallbackInfoReturnable<Pack.Position> cir) {
        if (getId().equals(FIXED_PACK_ID)) cir.setReturnValue(Pack.Position.TOP);
    }
}
