package com.mrmelon54.DraggableLists.mixin.server;

import com.mrmelon54.DraggableLists.DragList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(JoinMultiplayerScreen.class)
public abstract class JoinMultiplayerScreenMixin extends Screen {
    @Shadow
    protected @Nullable ServerSelectionList serverSelectionList;

    protected JoinMultiplayerScreenMixin(Component component) {
        super(component);
    }

    @Inject(method = "join", at = @At("HEAD"))
    private void injectedConnect(ServerData data, CallbackInfo info) {
        if (serverSelectionList instanceof DragList<?, ?> dragList) dragList.draggable_lists$cancelDragging();
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (serverSelectionList != null && serverSelectionList.isDragging()) serverSelectionList.mouseReleased(event);
        return super.mouseReleased(event);
    }

    @Inject(method = "onClose", at = @At("HEAD"))
    private void cancelDraggingOnClose(CallbackInfo ci) {
        if (serverSelectionList instanceof DragList<?, ?> dragList) dragList.draggable_lists$cancelDragging();
    }
}
