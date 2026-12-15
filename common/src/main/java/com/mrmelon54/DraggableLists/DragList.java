package com.mrmelon54.DraggableLists;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;

public interface DragList<T, E extends ObjectSelectionList.Entry<?>> {
    DragItem<T, E> draggable_lists$getEntryAtPosition(double mouseX, double mouseY);

    int draggable_lists$getIndexOfEntry(DragItem<T, E> selectedItem);

    void draggable_lists$setDragging(boolean b);

    /**
     * Index of the first entry that can be dragged. Entries before it, such as the pack list title,
     * stay where they are.
     */
    int draggable_lists$getFirstDraggableIndex();

    /**
     * Index of the last entry that can be dragged.
     */
    int draggable_lists$getLastDraggableIndex();

    int draggable_lists$getY();

    int draggable_lists$getBottom();

    int draggable_lists$getItemHeight();

    int draggable_lists$getRowTop(int i);

    int draggable_lists$getRowBottom(int i);

    double draggable_lists$getRowLeft();

    int draggable_lists$getRowWidth();

    double draggable_lists$getScrollAmount();

    void draggable_lists$setScrollAmount(double v);

    void draggable_lists$moveEntry(DragItem<T, E> item, int n);

    int draggable_lists$getItemCount();

    void draggable_lists$renderItem(GuiGraphicsExtractor graphics, int i, int rowTop);

    void draggable_lists$cancelDragging();
}
