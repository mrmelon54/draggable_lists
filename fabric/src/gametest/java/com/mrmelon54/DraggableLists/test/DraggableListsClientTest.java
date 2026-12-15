package com.mrmelon54.DraggableLists.test;

import com.mrmelon54.DraggableLists.DragItem;
import com.mrmelon54.DraggableLists.DragList;
import com.mrmelon54.DraggableLists.DragManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.packs.TransferableSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Drags entries in the server list and the resource pack list with real mouse input and checks the new order.
 */
public class DraggableListsClientTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("draggable_lists-gametest");
    private static final List<String> TEST_PACKS = List.of("dl_test_a", "dl_test_b", "dl_test_c");
    // FixedTestPackMixin marks this pack as fixed at the top of the list
    private static final String FIXED_PACK = "dl_fixed_pack";
    // Minecraft 26.4 numbers mouse buttons from 1, see MouseButtonInfo.isLeftMouse
    private static final int LEFT_BUTTON = 1;

    @Override
    public void runTest(ClientGameTestContext context) {
        // Load every mixin target now, so a missing target fails here.
        context.runOnClient(client -> MixinEnvironment.getCurrentEnvironment().audit());
        LOGGER.info("Check passed: all mixins apply");

        testServerList(context);
        testPackList(context);
    }

    private static void testServerList(ClientGameTestContext context) {
        // Unreachable addresses, so pinging fails fast and nothing leaves the machine.
        context.runOnClient(client -> {
            ServerList servers = new ServerList(client);
            for (String name : List.of("Server A", "Server B", "Server C", "Server D")) {
                servers.add(new ServerData(name, "127.0.0.1:1", ServerData.Type.OTHER), false);
            }
            servers.save();
        });
        context.setScreen(() -> new JoinMultiplayerScreen(new TitleScreen()));
        context.waitFor(client -> serverList(client) != null && serverEntries(client).size() == 4);
        check(serverNames(context).equals(List.of("Server A", "Server B", "Server C", "Server D")), "the server list starts as A, B, C, D");

        // Clicking the move up arrow of Server B does nothing, because the arrows are hidden by default.
        double[] arrow = context.computeOnClient(client -> {
            ServerSelectionList.OnlineServerEntry entry = serverEntries(client).get(1);
            return new double[]{entry.getContentX() + 8, entry.getContentY() + 8};
        });
        click(context, arrow[0], arrow[1]);
        check(serverNames(context).equals(List.of("Server A", "Server B", "Server C", "Server D")), "the hidden move up arrow does not move Server B");

        // Drag Server A by its name onto the row of Server C.
        double[] from = serverRowPoint(context, 0);
        double[] to = serverRowPoint(context, 2);
        startDrag(context, from[0], from[1], to[1]);
        check(context.computeOnClient(client -> isHoldingEntry(serverList(client))), "the server list is dragging an entry");
        context.takeScreenshot("dl-server-dragging");
        context.getInput().releaseMouse(LEFT_BUTTON);
        context.waitTick();
        check(!context.computeOnClient(client -> isHoldingEntry(serverList(client))), "releasing the mouse ends the drag");
        List<String> names = serverNames(context);
        check(names.equals(List.of("Server B", "Server C", "Server A", "Server D")), "dropping Server A on the third row moves it there " + names);
        List<String> saved = context.computeOnClient(client -> {
            ServerList servers = new ServerList(client);
            servers.load();
            List<String> list = new ArrayList<>();
            for (int i = 0; i < servers.size(); i++) list.add(servers.get(i).name);
            return list;
        });
        check(saved.equals(names), "the new order is saved to servers.dat " + saved);
        context.takeScreenshot("dl-server-dropped");

        // Closing the screen in the middle of a drag drops the entry without moving it.
        double[] fromD = serverRowPoint(context, 3);
        double[] toB = serverRowPoint(context, 0);
        startDrag(context, fromD[0], fromD[1], toB[1]);
        check(context.computeOnClient(client -> isHoldingEntry(serverList(client))), "a second drag starts");
        context.runOnClient(client -> client.gui.screen().onClose());
        context.getInput().releaseMouse(LEFT_BUTTON);
        context.waitTick();
        List<String> afterClose = context.computeOnClient(client -> {
            ServerList servers = new ServerList(client);
            servers.load();
            List<String> list = new ArrayList<>();
            for (int i = 0; i < servers.size(); i++) list.add(servers.get(i).name);
            return list;
        });
        check(afterClose.equals(names), "closing the screen mid-drag leaves the saved order alone " + afterClose);
        check(context.computeOnClient(client -> client.gui.screen() instanceof TitleScreen), "closing the server screen goes back to the title screen");
    }

    private static void testPackList(ClientGameTestContext context) {
        Path packDir = context.computeOnClient(Minecraft::getResourcePackDirectory);
        for (String id : TEST_PACKS) writePack(packDir.resolve(id), id);
        writePack(packDir.resolve(FIXED_PACK), FIXED_PACK);
        context.runOnClient(client -> client.getResourcePackRepository().reload());
        context.setScreen(() -> new PackSelectionScreen(Minecraft.getInstance().getResourcePackRepository(), repository -> {
        }, packDir, Component.literal("Resource packs")));
        context.waitFor(client -> packLists(client).size() == 2);

        // Select the fixed pack and the three test packs. The fixed pack stays at the top, and each test pack
        // goes to the top of the rest of the selected list.
        context.runOnClient(client -> {
            TransferableSelectionList available = packLists(client).get(1);
            for (String id : Stream.concat(Stream.of(FIXED_PACK), TEST_PACKS.stream()).toList()) {
                for (TransferableSelectionList.Entry entry : List.copyOf(available.children())) {
                    if (entry.getPackId().equals("file/" + id) && entry instanceof DragItem<?, ?> item
                            && item.draggable_lists$getUnderlyingData() instanceof PackSelectionModel.Entry pack) {
                        pack.select();
                    }
                }
            }
        });
        context.waitTick();
        List<String> before = selectedTestPacks(context);
        check(before.equals(List.of("file/dl_test_c", "file/dl_test_b", "file/dl_test_a")), "the selected list starts with c, b, a " + before);
        List<String> fullStart = selectedModelIds(context);
        LOGGER.info("Selected packs, top to bottom: {}, fixed position: {}", fullStart, selectedModelFixed(context));
        check(fullStart.getFirst().equals("file/" + FIXED_PACK) && selectedModelFixed(context).getFirst(), "the fixed test pack is selected at the top");
        check(context.computeOnClient(client -> ((DragList<?, ?>) packLists(client).get(0)).draggable_lists$getEntryAtPosition(
                packLists(client).get(0).getRowLeft() + 60, packLists(client).get(0).getRowTop(0) + 4) == null), "the list title can't be dragged");

        // Drag pack c onto the row of pack a.
        int rowC = context.computeOnClient(client -> packRow(client, "file/dl_test_c"));
        int rowA = context.computeOnClient(client -> packRow(client, "file/dl_test_a"));
        double[] from = packRowPoint(context, rowC);
        double[] to = packRowPoint(context, rowA);
        startDrag(context, from[0], from[1], to[1]);
        check(context.computeOnClient(client -> isHoldingEntry(packLists(client).get(0))), "the selected pack list is dragging an entry");
        context.takeScreenshot("dl-pack-dragging");
        context.getInput().releaseMouse(LEFT_BUTTON);
        context.waitTick();
        List<String> after = selectedTestPacks(context);
        check(after.equals(List.of("file/dl_test_b", "file/dl_test_a", "file/dl_test_c")), "dropping pack c on the row of pack a moves it there " + after);
        context.takeScreenshot("dl-pack-dropped");
        check(selectedModelIds(context).getFirst().equals("file/" + FIXED_PACK), "the drag leaves the fixed pack at the top");

        // Drag pack c onto the row of the fixed pack at the top. Like the vanilla move buttons, it stops below the
        // fixed pack, and the fixed pack keeps its place.
        List<String> fullBefore = selectedModelIds(context);
        double[] fromC0 = packRowPoint(context, context.computeOnClient(client -> packRow(client, "file/dl_test_c")));
        double[] toFixed = packRowPoint(context, context.computeOnClient(client -> packRow(client, "file/" + FIXED_PACK)));
        startDrag(context, fromC0[0], fromC0[1], toFixed[1]);
        context.getInput().releaseMouse(LEFT_BUTTON);
        context.waitTick();
        List<String> expectedFixed = new ArrayList<>(fullBefore);
        expectedFixed.remove("file/dl_test_c");
        expectedFixed.add(fullBefore.indexOf("file/" + FIXED_PACK) + 1, "file/dl_test_c");
        List<String> afterFixed = selectedModelIds(context);
        check(afterFixed.equals(expectedFixed), "dropping pack c on the fixed pack stops it below the fixed pack " + afterFixed);
        context.takeScreenshot("dl-pack-below-fixed");

        // Filter the list with the search box and drag in the filtered list. The hidden packs keep their places.
        setPackSearch(context, "dl_test");
        context.waitTick();
        List<String> visible = selectedTestPacks(context);
        check(visible.equals(List.of("file/dl_test_c", "file/dl_test_b", "file/dl_test_a"))
                && context.computeOnClient(client -> packLists(client).get(0).children().size()) == 4, "the search box shows only the test packs " + visible);
        List<String> fullFiltered = selectedModelIds(context);
        double[] fromA1 = packRowPoint(context, context.computeOnClient(client -> packRow(client, "file/dl_test_a")));
        double[] toC1 = packRowPoint(context, context.computeOnClient(client -> packRow(client, "file/dl_test_c")));
        startDrag(context, fromA1[0], fromA1[1], toC1[1]);
        context.getInput().releaseMouse(LEFT_BUTTON);
        context.waitTick();
        List<String> expectedFiltered = new ArrayList<>(fullFiltered);
        expectedFiltered.remove("file/dl_test_a");
        expectedFiltered.add(fullFiltered.indexOf("file/dl_test_c"), "file/dl_test_a");
        List<String> afterFiltered = selectedModelIds(context);
        check(afterFiltered.equals(expectedFiltered), "dropping pack a on pack c in the filtered list moves it there and leaves the hidden packs alone " + afterFiltered);

        // Change the search text during a drag. The list is rebuilt with new entries, so the drag is dropped
        // and nothing moves.
        double[] fromA2 = packRowPoint(context, context.computeOnClient(client -> packRow(client, "file/dl_test_a")));
        double[] toB2 = packRowPoint(context, context.computeOnClient(client -> packRow(client, "file/dl_test_b")));
        startDrag(context, fromA2[0], fromA2[1], toB2[1]);
        check(context.computeOnClient(client -> isHoldingEntry(packLists(client).get(0))), "a drag starts in the filtered list");
        setPackSearch(context, "dl_test_");
        context.waitTicks(2);
        check(!context.computeOnClient(client -> isHoldingEntry(packLists(client).get(0))), "rebuilding the list mid-drag drops the drag");
        context.getInput().releaseMouse(LEFT_BUTTON);
        context.waitTick();
        check(selectedModelIds(context).equals(afterFiltered), "rebuilding the list mid-drag moves nothing");
        setPackSearch(context, "");
        context.waitTick();

        // Close the screen mid-drag. The drag is dropped and the screen saves the order from before it.
        List<String> beforeClose = selectedTestPacks(context);
        double[] fromB = packRowPoint(context, context.computeOnClient(client -> packRow(client, "file/dl_test_b")));
        double[] toC = packRowPoint(context, context.computeOnClient(client -> packRow(client, "file/dl_test_c")));
        startDrag(context, fromB[0], fromB[1], toC[1]);
        check(context.computeOnClient(client -> isHoldingEntry(packLists(client).get(0))), "a second pack drag starts");
        context.runOnClient(client -> client.gui.screen().onClose());
        context.getInput().releaseMouse(LEFT_BUTTON);
        context.waitTick();
        List<String> applied = context.computeOnClient(client -> {
            List<String> ids = new ArrayList<>(client.getResourcePackRepository().getSelectedIds());
            ids.removeIf(id -> !id.startsWith("file/dl_test_"));
            return ids;
        });
        // The repository lists packs bottom to top, the screen lists them top to bottom.
        check(applied.equals(beforeClose.reversed()), "closing the screen applies the order from before the drag " + applied);
        // The test passes a callback that does nothing, so the screen stays open until it is replaced.
        context.setScreen(TitleScreen::new);
    }

    /**
     * Whether the list's drag manager holds an entry. The list's own dragging flag is not enough,
     * because vanilla sets it on any click.
     */
    private static boolean isHoldingEntry(Object list) {
        try {
            for (Field field : list.getClass().getDeclaredFields()) {
                if (field.getType() == DragManager.class) {
                    field.setAccessible(true);
                    Object manager = field.get(list);
                    Field selected = DragManager.class.getDeclaredField("selectedItem");
                    selected.setAccessible(true);
                    return selected.get(manager) != null;
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
        return false;
    }

    private static void startDrag(ClientGameTestContext context, double x, double fromY, double toY) {
        double scale = context.computeOnClient(DraggableListsClientTest::windowScale);
        // wait so the press is not taken as the second half of a double click, which joins a server
        context.waitTicks(10);
        context.getInput().setCursorPos(x * scale, fromY * scale);
        context.waitTick();
        context.getInput().holdMouse(LEFT_BUTTON);
        context.waitTick();
        int steps = 8;
        for (int i = 1; i <= steps; i++) {
            double y = fromY + (toY - fromY) * i / steps;
            context.getInput().setCursorPos(x * scale, y * scale);
            context.waitTick();
        }
    }

    private static void click(ClientGameTestContext context, double x, double y) {
        double scale = context.computeOnClient(DraggableListsClientTest::windowScale);
        context.getInput().setCursorPos(x * scale, y * scale);
        context.waitTick();
        context.getInput().pressMouse(LEFT_BUTTON);
        context.waitTick();
    }

    private static double windowScale(Minecraft client) {
        return (double) client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth();
    }

    private static ServerSelectionList serverList(Minecraft client) {
        Screen screen = client.gui.screen();
        if (!(screen instanceof JoinMultiplayerScreen)) return null;
        for (var child : screen.children()) {
            if (child instanceof ServerSelectionList list) return list;
        }
        return null;
    }

    private static List<ServerSelectionList.OnlineServerEntry> serverEntries(Minecraft client) {
        List<ServerSelectionList.OnlineServerEntry> list = new ArrayList<>();
        for (ServerSelectionList.Entry entry : serverList(client).children()) {
            if (entry instanceof ServerSelectionList.OnlineServerEntry online) list.add(online);
        }
        return list;
    }

    private static List<String> serverNames(ClientGameTestContext context) {
        return context.computeOnClient(client -> serverEntries(client).stream().map(e -> e.getServerData().name).toList());
    }

    private static double[] serverRowPoint(ClientGameTestContext context, int row) {
        return context.computeOnClient(client -> {
            ServerSelectionList.OnlineServerEntry entry = serverEntries(client).get(row);
            return new double[]{entry.getContentX() + 100, entry.getContentYMiddle()};
        });
    }

    private static List<TransferableSelectionList> packLists(Minecraft client) {
        List<TransferableSelectionList> lists = new ArrayList<>();
        if (client.gui.screen() instanceof PackSelectionScreen screen) {
            for (var child : screen.children()) {
                if (child instanceof TransferableSelectionList list) lists.add(list);
            }
        }
        // The selected list is added after the available list, so put it first.
        return lists.reversed();
    }

    private static int packRow(Minecraft client, String id) {
        List<TransferableSelectionList.Entry> children = packLists(client).get(0).children();
        for (int i = 0; i < children.size(); i++) {
            if (children.get(i).getPackId().equals(id)) return i;
        }
        return -1;
    }

    private static double[] packRowPoint(ClientGameTestContext context, int row) {
        return context.computeOnClient(client -> {
            TransferableSelectionList.Entry entry = packLists(client).get(0).children().get(row);
            return new double[]{entry.getContentX() + 80, entry.getContentYMiddle()};
        });
    }

    private static List<String> selectedTestPacks(ClientGameTestContext context) {
        return context.computeOnClient(client -> packLists(client).get(0).children().stream()
                .map(TransferableSelectionList.Entry::getPackId)
                .filter(id -> id.startsWith("file/dl_test_"))
                .toList());
    }

    private static Object packScreenField(Minecraft client, String name) {
        try {
            Field field = PackSelectionScreen.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(client.gui.screen());
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * All selected packs, top to bottom, including packs the search box hides.
     */
    private static List<String> selectedModelIds(ClientGameTestContext context) {
        return context.computeOnClient(client -> ((PackSelectionModel) packScreenField(client, "model")).getSelected()
                .map(PackSelectionModel.Entry::getId).toList());
    }

    private static List<Boolean> selectedModelFixed(ClientGameTestContext context) {
        return context.computeOnClient(client -> ((PackSelectionModel) packScreenField(client, "model")).getSelected()
                .map(PackSelectionModel.Entry::isFixedPosition).toList());
    }

    private static void setPackSearch(ClientGameTestContext context, String text) {
        context.runOnClient(client -> ((EditBox) packScreenField(client, "search")).setValue(text));
    }

    private static void writePack(Path dir, String id) {
        try {
            Files.createDirectories(dir);
            int format = SharedConstants.getCurrentVersion().packVersion(PackType.CLIENT_RESOURCES).major();
            String meta = "{\"pack\":{\"description\":\"Draggable Lists test pack " + id + "\",\"min_format\":" + format + ",\"max_format\":" + format + "}}";
            Files.writeString(dir.resolve("pack.mcmeta"), meta, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError("Check failed: " + description);
        LOGGER.info("Check passed: {}", description);
    }
}
