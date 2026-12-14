package io.github.mccreeper1318.pheads;

import io.papermc.paper.event.block.BlockBreakBlockEvent;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.BlockState;
import org.bukkit.block.Skull;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Keeps trophy item data on the skull's own block entity. Never creates a new
 * drop: restoration is limited to an unambiguous existing vanilla drop.
 */
final class PrizeHeadBlockListener implements Listener {

    static final NamespacedKey STORED_PRIZE = new NamespacedKey("pheads", "placed_prize");
    private final Logger logger;

    PrizeHeadBlockListener(Logger logger) {
        this.logger = logger;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (event.isCancelled() || !event.canBuild()) {
            return;
        }
        // Do not snapshot arbitrary tile entities for unrelated placements.
        if (itemMaterial(event.getBlockPlaced().getType()) == null) {
            return;
        }
        if (event.getBlockPlaced().getState() instanceof Skull skull) {
            storePlacedPrize(skull, event.getItemInHand());
        }
    }

    void storePlacedPrize(Skull skull, ItemStack placed) {
        Material expected = itemMaterial(skull.getType());
        if (expected == null) {
            return;
        }
        var data = skull.getPersistentDataContainer();
        try {
            if (placed.getType() == expected && HeadItemFactory.isPrize(placed)) {
                // Store only the item represented by this block, even if placed
                // from a stack. Raw NBT serialization retains profile/components.
                data.set(STORED_PRIZE, PersistentDataType.BYTE_ARRAY,
                        placed.asOne().serializeAsBytes());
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
        ItemStack stored = readPrize(event.getBlockState());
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
        ItemStack stored = readPrize(event.getBlock().getState());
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
                    .get(STORED_PRIZE, PersistentDataType.BYTE_ARRAY);
            if (encoded == null || encoded.length == 0) {
                return null;
            }
            ItemStack stored = ItemStack.deserializeBytes(encoded);
            return stored.getType() == expected && stored.getAmount() == 1
                    && HeadItemFactory.isPrize(stored) ? stored : null;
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
