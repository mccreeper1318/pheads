package io.github.mccreeper1318.pheads;

import static org.junit.jupiter.api.Assertions.*;

import io.papermc.paper.event.block.BlockBreakBlockEvent;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.logging.Logger;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Skull;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.persistence.PersistentDataContainerMock;

class PrizeHeadBlockListenerTest {

    private final PrizeHeadBlockListener listener =
            new PrizeHeadBlockListener(Logger.getLogger("pheads-test"));

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void variantPrizeSurvivesBlockStorageAndRepeatedPickup() {
        Sheep sheep = proxy(Sheep.class, (method, args) ->
                method.equals("getColor") ? DyeColor.RED : null);
        ItemStack original = HeadItemFactory.createPrize(HeadType.SHEEP, sheep);
        original.setAmount(12);
        for (Material blockType : List.of(Material.PLAYER_HEAD, Material.PLAYER_WALL_HEAD)) {
            PersistentDataContainerMock data = new PersistentDataContainerMock();
            AtomicInteger updates = new AtomicInteger();
            Skull placed = skull(blockType, data, updates);
            listener.storePlacedPrize(placed, original);
            assertEquals(1, updates.get());
            assertEquals(12, original.getAmount());
            byte[] saved = data.get(PrizeHeadBlockListener.STORED_PRIZE, PersistentDataType.BYTE_ARRAY);
            assertNotNull(saved);

            // A fresh state and listener read durable bytes instead of an in-memory map.
            PersistentDataContainerMock reloaded = new PersistentDataContainerMock();
            reloaded.set(PrizeHeadBlockListener.STORED_PRIZE, PersistentDataType.BYTE_ARRAY, saved.clone());
            Skull snapshot = skull(blockType, reloaded, new AtomicInteger());
            AtomicReference<ItemStack> drop = new AtomicReference<>(new ItemStack(Material.PLAYER_HEAD));
            var freshListener = new PrizeHeadBlockListener(Logger.getLogger("pheads-test"));
            freshListener.onPlayerDrop(dropEvent(snapshot, drop));
            assertPrizeEquals(original, drop.get());
            listener.storePlacedPrize(placed, drop.get());
            assertPrizeEquals(original, listener.readPrize(placed));
        }
    }

    @Test
    void nativeWallAndFloorSkullsRestoreOnlyExistingSingleDrop() {
        for (Material type : List.of(Material.CREEPER_HEAD, Material.CREEPER_WALL_HEAD)) {
            ItemStack original = HeadItemFactory.createPrize(HeadType.CREEPER);
            Skull placed = skull(type, new PersistentDataContainerMock(), new AtomicInteger());
            listener.storePlacedPrize(placed, original);
            AtomicReference<ItemStack> drop = new AtomicReference<>(new ItemStack(Material.CREEPER_HEAD));
            listener.onPlayerDrop(dropEvent(placed, drop));
            assertPrizeEquals(original, drop.get());
        }
    }

    @Test
    void cancelledEmptyAndOrdinaryDropsAreNotReplaced() {
        ItemStack prize = HeadItemFactory.createPrize(HeadType.PIG);
        PersistentDataContainerMock data = new PersistentDataContainerMock();
        Skull state = skull(Material.PLAYER_HEAD, data, new AtomicInteger());
        listener.storePlacedPrize(state, prize);
        AtomicReference<ItemStack> drop = new AtomicReference<>(new ItemStack(Material.PLAYER_HEAD));
        BlockDropItemEvent cancelled = dropEvent(state, drop);
        cancelled.setCancelled(true);
        listener.onPlayerDrop(cancelled);
        assertFalse(HeadItemFactory.isPrize(drop.get()));
        BlockDropItemEvent noDrops = dropEvent(state, drop);
        noDrops.getItems().clear();
        listener.onPlayerDrop(noDrops);
        assertTrue(noDrops.getItems().isEmpty());
        listener.storePlacedPrize(state, HeadItemFactory.create(HeadType.PIG));
        assertFalse(data.has(PrizeHeadBlockListener.STORED_PRIZE));
        listener.onPlayerDrop(dropEvent(state, drop));
        assertFalse(HeadItemFactory.isPrize(drop.get()));
    }

    @Test
    void cancelledOrDeniedPlacementDoesNotStoreMetadata() {
        PersistentDataContainerMock data = new PersistentDataContainerMock();
        Skull state = skull(Material.PLAYER_HEAD, data, new AtomicInteger());
        Block block = block(state);
        ItemStack prize = HeadItemFactory.createPrize(HeadType.PIG);
        BlockPlaceEvent cancelled = new BlockPlaceEvent(block, state, block, prize,
                player(), true, EquipmentSlot.HAND);
        cancelled.setCancelled(true);
        listener.onPlace(cancelled);
        assertFalse(data.has(PrizeHeadBlockListener.STORED_PRIZE));
        BlockPlaceEvent denied = new BlockPlaceEvent(block, state, block, prize,
                player(), false, EquipmentSlot.HAND);
        listener.onPlace(denied);
        assertFalse(data.has(PrizeHeadBlockListener.STORED_PRIZE));
    }

    @Test
    void successfulPlacementPersistsAndNonPlayerBreakRestoresExistingDrop() {
        ItemStack original = HeadItemFactory.createPrize(HeadType.PIG);
        PersistentDataContainerMock data = new PersistentDataContainerMock();
        AtomicInteger updates = new AtomicInteger();
        Skull state = skull(Material.PLAYER_WALL_HEAD, data, updates);
        Block block = block(state);
        listener.onPlace(new BlockPlaceEvent(block, state, block, original,
                player(), true, EquipmentSlot.OFF_HAND));
        assertEquals(1, updates.get());
        assertTrue(data.has(PrizeHeadBlockListener.STORED_PRIZE));

        List<ItemStack> drops = new ArrayList<>(List.of(new ItemStack(Material.PLAYER_HEAD)));
        listener.onBlockBreakBlock(new BlockBreakBlockEvent(block, block, drops));
        assertEquals(1, drops.size());
        assertPrizeEquals(original, drops.getFirst());

        List<ItemStack> noDrops = new ArrayList<>();
        listener.onBlockBreakBlock(new BlockBreakBlockEvent(block, block, noDrops));
        assertTrue(noDrops.isEmpty());
    }

    @Test
    void mismatchedOrAmbiguousDropIsNotUpgraded() {
        ItemStack prize = HeadItemFactory.createPrize(HeadType.PIG);
        ItemStack normal = new ItemStack(Material.PLAYER_HEAD);
        assertEquals(-1, PrizeHeadBlockListener.matchingDrop(prize, List.of()));
        assertEquals(-1, PrizeHeadBlockListener.matchingDrop(prize, List.of(normal, normal.clone())));
        assertEquals(-1, PrizeHeadBlockListener.matchingDrop(prize, List.of(new ItemStack(Material.PLAYER_HEAD, 2))));
        assertEquals(-1, PrizeHeadBlockListener.matchingDrop(prize, List.of(new ItemStack(Material.CREEPER_HEAD))));
        assertEquals(-1, PrizeHeadBlockListener.matchingDrop(prize, List.of(HeadItemFactory.createPrize(HeadType.COW))));
        assertEquals(1, PrizeHeadBlockListener.matchingDrop(prize, List.of(new ItemStack(Material.STONE), normal)));
    }

    @Test
    void wrongMaterialSnapshotAndMissingDataFailClosed() {
        PersistentDataContainerMock data = new PersistentDataContainerMock();
        Skull nativeSkull = skull(Material.CREEPER_HEAD, data, new AtomicInteger());
        assertNull(listener.readPrize(nativeSkull));
        data.set(PrizeHeadBlockListener.STORED_PRIZE, PersistentDataType.BYTE_ARRAY,
                PrizeHeadSnapshot.capture(HeadItemFactory.createPrize(HeadType.PIG)));
        assertNull(listener.readPrize(nativeSkull));
    }

    @Test
    void explicitTrophyFieldsRestoreEvenWithoutRawItemSerialization() {
        Sheep sheep = proxy(Sheep.class, (method, args) ->
                method.equals("getColor") ? DyeColor.RED : null);
        for (ItemStack original : List.of(HeadItemFactory.createPrize(HeadType.CREEPER),
                HeadItemFactory.createPrize(HeadType.SHEEP, sheep))) {
            var json = com.google.gson.JsonParser.parseString(
                    new String(PrizeHeadSnapshot.capture(original),
                            java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            json.remove("rawItem");
            ItemStack restored = PrizeHeadSnapshot.restore(
                    json.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8), original.getType());
            assertPrizeEquals(original, restored);
        }
    }

    private static void assertPrizeEquals(ItemStack original, ItemStack restored) {
        assertNotNull(restored);
        assertEquals(1, restored.getAmount());
        assertEquals(original.getType(), restored.getType());
        assertTrue(HeadItemFactory.isPrize(restored));
        var expected = original.getItemMeta();
        var actual = restored.getItemMeta();
        assertEquals(expected.displayName(), actual.displayName());
        assertEquals(expected.lore(), actual.lore());
        assertTrue(actual.getEnchantmentGlintOverride());
        assertEquals(expected.getPersistentDataContainer().getKeys(),
                actual.getPersistentDataContainer().getKeys());
        if (original.getType() == Material.PLAYER_HEAD) {
            var expectedProfile = ((SkullMeta) expected).getPlayerProfile();
            var actualProfile = ((SkullMeta) actual).getPlayerProfile();
            assertNotNull(actualProfile);
            assertEquals(expectedProfile.getId(), actualProfile.getId());
            assertEquals(expectedProfile.getTextures().getSkin(),
                    actualProfile.getTextures().getSkin());
        }
    }

    private static BlockDropItemEvent dropEvent(Skull state, AtomicReference<ItemStack> stack) {
        Item item = proxy(Item.class, (method, args) -> switch (method) {
            case "getItemStack" -> stack.get();
            case "setItemStack" -> { stack.set((ItemStack) args[0]); yield null; }
            default -> null;
        });
        return new BlockDropItemEvent(block(state), state, player(), new ArrayList<>(List.of(item)));
    }

    private static Player player() {
        return proxy(Player.class, (method, args) -> null);
    }

    private static Block block(Skull state) {
        return proxy(Block.class, (method, args) -> switch (method) {
            case "getType" -> state.getType();
            case "getState" -> state;
            default -> null;
        });
    }

    private static Skull skull(Material material, PersistentDataContainerMock data, AtomicInteger updates) {
        return proxy(Skull.class, (method, args) -> switch (method) {
            case "getType" -> material;
            case "getPersistentDataContainer" -> data;
            case "update" -> { updates.incrementAndGet(); yield true; }
            default -> null;
        });
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, BiFunction<String, Object[], Object> handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (object, method, args) -> switch (method.getName()) {
                    case "hashCode" -> System.identityHashCode(object);
                    case "equals" -> object == args[0];
                    case "toString" -> type.getSimpleName() + " test proxy";
                    default -> handler.apply(method.getName(), args);
                });
    }
}
