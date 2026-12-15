package com.mrmelon54.DraggableLists;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class Cursor {
    /**
     * Minecraft 26.4 picks the cursor every frame from what the GUI asks for, so the dragging cursor
     * is requested while an entry is dragged and goes back to normal on its own.
     */
    public static void requestDragging(GuiGraphicsExtractor graphics) {
        graphics.requestCursor(CursorTypes.RESIZE_NS);
    }
}
