package com.mrmelon54.DraggableLists.duck;

import net.minecraft.server.packs.repository.Pack;

public interface AbstractPackDuckProvider {
    Pack draggable_lists$getPack();

    /**
     * Moves this pack to the position that the target pack has in the same list. The pack list can
     * be filtered by the search box, so positions on screen do not always match positions in the list.
     */
    void draggable_lists$moveToPositionOf(AbstractPackDuckProvider target);
}
