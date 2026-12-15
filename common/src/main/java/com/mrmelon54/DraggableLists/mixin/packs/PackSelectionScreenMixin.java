package com.mrmelon54.DraggableLists.mixin.packs;

import com.mrmelon54.DraggableLists.DragList;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.packs.TransferableSelectionList;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PackSelectionScreen.class)
public abstract class PackSelectionScreenMixin {
    @Shadow
    private @Nullable TransferableSelectionList selectedPackList;

    @Shadow
    private @Nullable TransferableSelectionList availablePackList;

    @Inject(method = "onClose", at = @At("HEAD"))
    private void cancelDraggingOnClose(CallbackInfo ci) {
        if (selectedPackList instanceof DragList<?, ?> dragList) dragList.draggable_lists$cancelDragging();
        if (availablePackList instanceof DragList<?, ?> dragList) dragList.draggable_lists$cancelDragging();
    }
}
