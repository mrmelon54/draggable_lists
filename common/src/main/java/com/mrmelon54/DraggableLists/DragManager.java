package com.mrmelon54.DraggableLists;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

public class DragManager<T, E extends ObjectSelectionList.Entry<?>> {
    private final DragList<T, E> dragList;
    private DragItem<T, E> selectedItem;
    private double draggingStartX = 0;
    private double draggingStartY = 0;
    private double draggingOffsetX = 0;
    private double draggingOffsetY = 0;
    private double softScrollingTimer = 0;
    private double softScrollingOrigin = 0;

    public DragManager(DragList<T, E> dragList) {
        this.dragList = dragList;
    }

    public boolean mouseReleased(double mouseX, double mouseY) {
        dragList.draggable_lists$setDragging(false);
        if (selectedItem == null) return false;

        DragItem<T, E> selectedItem1 = selectedItem;
        selectedItem = null;
        softScrollingTimer = 0;

        double y = capYCoordinate((int) mouseY, true);
        selectedItem1.draggable_lists$setBeingDragged(false);
        // the list was rebuilt during the drag, so the dragged entry is gone
        if (dragList.draggable_lists$getIndexOfEntry(selectedItem1) < 0) return false;

        DragItem<T, E> hoveredEntry = dragList.draggable_lists$getEntryAtPosition(mouseX, y);
        if (hoveredEntry == null) return false;

        T draggingData = selectedItem1.draggable_lists$getUnderlyingData();
        T hoveredData = hoveredEntry.draggable_lists$getUnderlyingData();

        // if the items are null, identical or a dragServerItem call fails then stop here
        return draggingData != null && hoveredData != null && draggingData != hoveredData && dragServerItem(selectedItem1, y);
    }

    public boolean mouseDragged(double mouseX, double mouseY) {
        if (selectedItem != null || !isCapMouseY((int) mouseY)) return selectedItem != null;

        selectedItem = dragList.draggable_lists$getEntryAtPosition(mouseX, mouseY);
        if (selectedItem == null) return false;

        // Save the mouse origin position and the offset for the top left corner of the widget
        draggingStartX = mouseX;
        draggingStartY = mouseY;
        // Row positions in 26.4 are the outer edges of the entry, and entry content starts 2 pixels inside them
        draggingOffsetX = dragList.draggable_lists$getRowLeft() + 2 - draggingStartX;
        int entryIndex = dragList.draggable_lists$getIndexOfEntry(selectedItem);
        if (entryIndex < 0) {
            selectedItem = null;
            return false;
        }
        draggingOffsetY = dragList.draggable_lists$getRowTop(entryIndex) + 2 - draggingStartY;

        // Don't grab if inside the server icon
        if (draggingOffsetX > -32f) {
            selectedItem = null;
            return false;
        }

        dragList.draggable_lists$setDragging(true);
        selectedItem.draggable_lists$getUnderlyingEntry().setFocused(true);
        selectedItem.draggable_lists$setBeingDragged(true);
        softScrollingTimer = 0;
        return true;
    }

    /**
     * Drops the dragged entry without moving it, for when the screen closes or a server is joined mid-drag.
     */
    public void cancelDragging() {
        dragList.draggable_lists$setDragging(false);
        if (selectedItem == null) return;
        selectedItem.draggable_lists$setBeingDragged(false);
        selectedItem = null;
        softScrollingTimer = 0;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        return selectedItem != null;
    }

    public void renderListItems(GuiGraphicsExtractor graphics) {
        int mouseY = graphics.mouseY();
        int n = dragList.draggable_lists$getItemCount();

        int draggingIndex = -1;
        int draggedPosition = -1;
        if (selectedItem != null) {
            draggingIndex = dragList.draggable_lists$getIndexOfEntry(selectedItem);
            draggedPosition = getIndexFromMouseY(mouseY);
            if (draggingIndex < 0 || draggedPosition < 0) {
                // The list was rebuilt during the drag, for example by the pack search box or a change in the
                // pack folder. The dragged entry is gone, so drop the drag.
                cancelDragging();
                draggingIndex = -1;
                draggedPosition = -1;
            }
        }

        for (int i = 0; i < n; i++) {
            int renderRow = otherItemIndexShift(i, draggingIndex, draggedPosition);
            int rowTop = dragList.draggable_lists$getRowTop(renderRow);
            int rowBottom = dragList.draggable_lists$getRowBottom(renderRow);
            if (rowBottom >= dragList.draggable_lists$getY() && rowTop <= dragList.draggable_lists$getBottom()) {
                if (i != draggingIndex) {
                    dragList.draggable_lists$renderItem(graphics, i, rowTop);
                }
            }
        }
    }

    private int otherItemIndexShift(int i, int draggingIndex, int draggedPosition) {
        if (i == draggingIndex) return draggedPosition;
        if (draggingIndex < draggedPosition) return i >= draggingIndex && i <= draggedPosition ? i - 1 : i;
        return i >= draggedPosition && i <= draggingIndex ? i + 1 : i;
    }


    public void renderWidget(GuiGraphicsExtractor graphics) {
        if (selectedItem == null) return;

        Cursor.requestDragging(graphics);
        int mouseY = graphics.mouseY();

        int z = Mth.floor(mouseY + draggingOffsetY);
        int x = Mth.floor(draggingStartX + draggingOffsetX);
        int y = capYCoordinate(z);
        int entryHeight = dragList.draggable_lists$getItemHeight() - 4;
        int entryWidth = dragList.draggable_lists$getRowWidth();

        graphics.pose().pushMatrix();
        float shaderColorValue = 191f / 255f;
        graphics.fill(x - 1, y - 1, x + entryWidth - 2, y + entryHeight + 1, ARGB.colorFromFloat(0.5f, shaderColorValue, shaderColorValue, shaderColorValue));
        selectedItem.draggable_lists$render(graphics, y, x, entryWidth, entryHeight);
        graphics.pose().popMatrix();

        if (y < z) {
            if (softScrollingTimer == 0) {
                softScrollingTimer = Util.getMillis();
                softScrollingOrigin = dragList.draggable_lists$getScrollAmount();
            }
            float f = (float) (Util.getMillis() - softScrollingTimer) / 5f;
            dragList.draggable_lists$setScrollAmount(softScrollingOrigin + f);
        } else if (y > z) {
            if (softScrollingTimer == 0) {
                softScrollingTimer = Util.getMillis();
                softScrollingOrigin = dragList.draggable_lists$getScrollAmount();
            }
            float f = (float) (Util.getMillis() - softScrollingTimer) / 5f;
            dragList.draggable_lists$setScrollAmount(softScrollingOrigin - f);
        } else {
            softScrollingTimer = 0;
        }
    }

    private int capYCoordinate(int y, boolean useScreenSpace) {
        int scrollableTop = dragList.draggable_lists$getY() + 4;
        int scrollableHeight = dragList.draggable_lists$getBottom() - dragList.draggable_lists$getY() - (useScreenSpace ? 2 : dragList.draggable_lists$getItemHeight() + 2);
        if (y < scrollableTop) y = scrollableTop;
        if (y > scrollableTop + scrollableHeight) y = scrollableTop + scrollableHeight;
        return y;
    }

    private int capYCoordinate(int y) {
        return capYCoordinate(y, false);
    }

    private boolean isCapMouseY(int y) {
        return capYCoordinate(y, true) == y;
    }

    /**
     * Entries in 26.4 know their own position, and the pack list title is an entry too, so the
     * index is counted from the first entry that can be dragged and kept within the draggable entries.
     * Returns -1 when the list has no draggable entries.
     */
    private int getIndexFromMouseY(double mouseY) {
        int first = dragList.draggable_lists$getFirstDraggableIndex();
        int last = dragList.draggable_lists$getLastDraggableIndex();
        if (last < first) return -1;
        int m = Mth.floor(mouseY) - dragList.draggable_lists$getRowTop(first);
        return Math.clamp(first + Math.floorDiv(m, dragList.draggable_lists$getItemHeight()), first, last);
    }

    private boolean dragServerItem(DragItem<T, E> item, double mouseY) {
        int n = getIndexFromMouseY(mouseY);
        if (n < 0) return false;
        dragList.draggable_lists$moveEntry(item, n);
        return true;
    }
}
