package com.mrmelon54.DraggableLists.mixin.packs;

import com.mrmelon54.DraggableLists.duck.AbstractPackDuckProvider;
import com.mrmelon54.DraggableLists.duck.ResourcePackOrganizerDuckProvider;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

@Mixin(PackSelectionModel.EntryBase.class)
public abstract class PackSelectionModel_EntryBaseMixin implements AbstractPackDuckProvider {
    @Shadow
    protected abstract List<Pack> getSelfList();

    @Shadow
    @Final
    private Pack pack;

    @Shadow
    @Final
    PackSelectionModel this$0;

    @Override
    public Pack draggable_lists$getPack() {
        return pack;
    }

    @Override
    public void draggable_lists$moveToPositionOf(AbstractPackDuckProvider target) {
        if (pack.isFixedPosition()) return;

        List<Pack> list = getSelfList();
        int i = list.indexOf(pack);
        int j = list.indexOf(target.draggable_lists$getPack());
        if (i < 0 || j < 0 || i == j) return;

        // Like the vanilla move buttons, a pack can't pass a fixed position pack, so stop next to the first one
        // in the way. Fixed position packs keep their places.
        int step = j > i ? 1 : -1;
        for (int k = i + step; k != j + step; k += step) {
            if (list.get(k).isFixedPosition()) {
                j = k - step;
                break;
            }
        }
        if (i == j) return;
        list.remove(i);
        list.add(j, pack);

        if (this$0 instanceof ResourcePackOrganizerDuckProvider duckProvider)
            duckProvider.draggable_lists$updateSelectedList((PackSelectionModel.EntryBase) (Object) this);
    }
}
