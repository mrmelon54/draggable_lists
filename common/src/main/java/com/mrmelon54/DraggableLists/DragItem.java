package com.mrmelon54.DraggableLists;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;

public interface DragItem<T, E extends ObjectSelectionList.Entry<?>> {
    T draggable_lists$getUnderlyingData();

    E draggable_lists$getUnderlyingEntry();

    void draggable_lists$render(GuiGraphicsExtractor graphics, int y, int x, int entryWidth, int entryHeight);

    void draggable_lists$setBeingDragged(boolean v);
}
