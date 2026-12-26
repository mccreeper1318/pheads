package io.github.mccreeper1318.pheads;

import io.papermc.paper.event.block.BlockBreakBlockEvent;
import io.papermc.paper.persistence.PersistentDataKey;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Skull;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * Keeps trophy item data on the skull's own block entity. Never creates a new
 * drop: restoration is limited to an unambiguous existing vanilla drop.
 */
final class PrizeHeadBlockListener implements Listener {

    static final PersistentDataKey<byte[]> STORED_PRIZE =
            PersistentDataKey.of(Key.key("pheads:placed_prize"), PersistentDataType.BYTE_ARRAY);
    private final Logger logger;
    private final Consumer<Runnable> nextTick;
    private final Map<BlockKey, PendingPlacement> pending = new HashMap<>();

    PrizeHeadBlockListener(Logger logger, Consumer<Runnable> nextTick) {
        this.logger = logger;
        this.nextTick = nextTick;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (event.isCancelled() || !event.canBuild()) {
            return;
        }
        Block block = event.getBlockPlaced();
        BlockKey key = BlockKey.of(block);
        // A newer accepted placement invalidates any older pending write at this location.
        pending.remove(key);
        Material expected = itemMaterial(block.getType());
        ItemStack placed = event.getItemInHand();
        if (expected == null || placed.getType() != expected || HeadItemFactory.prizeType(placed) == null) {
            return;
        }

        // Paper installs the captured tile entity only AFTER BlockPlaceEvent returns.
        // Never read/update the placed tile here. Capture the item while we still have it.
        ItemStack single = placed.asOne();
        HeadDropListener.clearToken(single);
        PendingPlacement placement = new PendingPlacement(block, block.getType(), single, event);
        pending.put(key, placement);
        nextTick.accept(() -> commitPlacement(key, placement));
    }

    private void commitPlacement(BlockKey key, PendingPlacement placement) {
        if (!pending.remove(key, placement) || placement.broken() || !placement.accepted()) {
            return;
        }
        Block block = placement.block;
        if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)
                || block.getType() != placement.blockMaterial) {
            return;
        }
        try {
            if (block.getState() instanceof Skull skull && placement.matches(skull)) {
                storePlacedPrize(skull, placement.item);
            }
        } catch (RuntimeException exception) {
            logger.log(Level.WARNING, "Could not access the final placed Prize Head skull.", exception);
        }
    }

    // A break before the deferred write must not leave a stale scheduled write.
    // Keep the pending item only until the existing drop event can use it.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (event.isCancelled()) {
            return;
        }
        BlockKey key = BlockKey.of(event.getBlock());
        PendingPlacement placement = pending.get(key);
        if (placement != null) {
            placement.breakEvent = event;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        var chunk = event.getChunk();
        // Flush while the chunk is still available, rather than loading it on the next tick.
        for (var entry : List.copyOf(pending.entrySet())) {
            BlockKey key = entry.getKey();
            if (key.worldId().equals(chunk.getWorld().getUID())
                    && (key.x() >> 4) == chunk.getX() && (key.z() >> 4) == chunk.getZ()) {
                commitPlacement(key, entry.getValue());
            }
        }
    }

    void flushPending() {
        for (var entry : List.copyOf(pending.entrySet())) {
            commitPlacement(entry.getKey(), entry.getValue());
        }
    }

    private ItemStack takePendingOrRead(Block block, BlockState state) {
        PendingPlacement placement = pending.remove(BlockKey.of(block));
        if (placement != null && placement.accepted() && placement.canRestoreDrop()
                && state instanceof Skull skull) {
            try {
                if (placement.matches(skull)) {
                    return placement.item;
                }
            } catch (RuntimeException exception) {
                logger.log(Level.WARNING, "Could not match the pending Prize Head skull.", exception);
            }
        }
        return readPrize(state);
    }

    private record BlockKey(UUID worldId, int x, int y, int z) {
        static BlockKey of(Block block) {
            return new BlockKey(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
        }
    }

    private static final class PendingPlacement {
        private final Block block;
        private final Material blockMaterial;
        private final ItemStack item;
        private final BlockPlaceEvent event;
        private BlockBreakEvent breakEvent;

        private PendingPlacement(Block block, Material blockMaterial, ItemStack item, BlockPlaceEvent event) {
            this.block = block;
            this.blockMaterial = blockMaterial;
            this.item = item;
            this.event = event;
        }

        private boolean accepted() {
            return !event.isCancelled() && event.canBuild();
        }

        private boolean broken() {
            return breakEvent != null && !breakEvent.isCancelled();
        }

        private boolean canRestoreDrop() {
            return !broken() || breakEvent.isDropItems();
        }

        @SuppressWarnings("deprecation") // compare the existing Paper profile contract, without resolving online
        private boolean matches(Skull skull) {
            // The final placed tile carries the item's custom name. A different name,
            // material, or profile indicates a replacement; fail closed.
            if (skull.getType() != blockMaterial
                    || !Objects.equals(skull.customName(), item.getItemMeta().displayName())) {
                return false;
            }
            if (item.getType() != Material.PLAYER_HEAD) {
                return true;
            }
            var expected = ((SkullMeta) item.getItemMeta()).getPlayerProfile();
            var actual = skull.getPlayerProfile();
            return expected != null && actual != null
                    && Objects.equals(expected.getId(), actual.getId())
                    && PrizeHeadSnapshot.sameTexture(expected.getTextures().getSkin(), actual.getTextures().getSkin())
                    && expected.getTextures().getSkinModel() == actual.getTextures().getSkinModel();
        }
    }

    void storePlacedPrize(Skull skull, ItemStack placed) {
        Material expected = itemMaterial(skull.getType());
        if (expected == null) {
            return;
        }
        var data = skull.getPersistentDataContainer();
        try {
            if (placed.getType() == expected && HeadItemFactory.prizeType(placed) != null) {
                // Store a single trophy's essential fields and optional raw item.
                data.set(STORED_PRIZE,
                        PrizeHeadSnapshot.capture(placed));
            } else if (data.has(STORED_PRIZE)) {
                // Never inherit a stale trophy record on an ordinary placement.
                data.remove(STORED_PRIZE);
            } else {
                return;
            }
            if (!skull.update(false, false)) {
                logger.warning("Could not persist Prize Head metadata: the placed skull changed.");
            }
        } catch (RuntimeException exception) {
            logger.log(Level.WARNING, "Could not persist Prize Head metadata.", exception);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerDrop(BlockDropItemEvent event) {
        if (event.isCancelled()) {
            return;
        }
        if (itemMaterial(event.getBlockState().getType()) == null) {
            return;
        }
        ItemStack stored = takePendingOrRead(event.getBlock(), event.getBlockState());
        if (stored == null) {
            return;
        }
        List<Item> items = event.getItems();
        int index = matchingDrop(stored, items.stream().map(Item::getItemStack).toList());
        if (index >= 0) {
            // Retain the original entity, position, velocity and drop policy.
            items.get(index).setItemStack(stored);
        }
    }

    // Paper exposes the source block and mutable drop list for piston/liquid
    // breakage. Explosions aggregate loot from multiple blocks and do not
    // expose a reliable per-block drop list through this API.
    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockBreakBlock(BlockBreakBlockEvent event) {
        if (itemMaterial(event.getBlock().getType()) == null) {
            return;
        }
        ItemStack stored = takePendingOrRead(event.getBlock(), event.getBlock().getState());
        if (stored == null) {
            return;
        }
        int index = matchingDrop(stored, event.getDrops());
        if (index >= 0) {
            event.getDrops().set(index, stored);
        }
    }

    ItemStack readPrize(BlockState state) {
        if (!(state instanceof Skull skull)) {
            return null;
        }
        Material expected = itemMaterial(skull.getType());
        if (expected == null) {
            return null;
        }
        try {
            byte[] encoded = skull.getPersistentDataContainer()
                    .get(STORED_PRIZE);
            if (encoded == null || encoded.length == 0) {
                return null;
            }
            return PrizeHeadSnapshot.restore(encoded, expected);
        } catch (RuntimeException exception) {
            // Keep the normal drop if saved data is invalid, rather than
            // preventing collection or guessing which trophy it once was.
            logger.log(Level.WARNING, "Could not restore saved Prize Head metadata.", exception);
            return null;
        }
    }

    static int matchingDrop(ItemStack stored, List<ItemStack> drops) {
        int index = -1;
        for (int i = 0; i < drops.size(); i++) {
            ItemStack drop = drops.get(i);
            if (drop == null || drop.getType() != stored.getType()) {
                continue;
            }
            // Never change the quantity of a combined or ambiguous drop, or
            // overwrite a distinct Prize Head supplied by another plugin.
            if (index >= 0 || drop.getAmount() != 1
                    || HeadItemFactory.isPrize(drop) && !stored.isSimilar(drop)) {
                return -1;
            }
            index = i;
        }
        return index;
    }

    static Material itemMaterial(Material blockMaterial) {
        return switch (blockMaterial) {
            case PLAYER_HEAD, PLAYER_WALL_HEAD -> Material.PLAYER_HEAD;
            case CREEPER_HEAD, CREEPER_WALL_HEAD -> Material.CREEPER_HEAD;
            case ZOMBIE_HEAD, ZOMBIE_WALL_HEAD -> Material.ZOMBIE_HEAD;
            case SKELETON_SKULL, SKELETON_WALL_SKULL -> Material.SKELETON_SKULL;
            case WITHER_SKELETON_SKULL, WITHER_SKELETON_WALL_SKULL -> Material.WITHER_SKELETON_SKULL;
            case PIGLIN_HEAD, PIGLIN_WALL_HEAD -> Material.PIGLIN_HEAD;
            case DRAGON_HEAD, DRAGON_WALL_HEAD -> Material.DRAGON_HEAD;
            default -> null;
        };
    }
}
