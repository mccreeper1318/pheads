package io.github.mccreeper1318.pheads;

import io.papermc.paper.persistence.PersistentDataKey;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.kyori.adventure.key.Key;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

final class HeadDropListener implements Listener {

    // A one-use, short-lived correlation token survives Paper copying the
    // death ItemStack into the actual Item entity. It is not a trophy marker.
    static final PersistentDataKey<String> SPAWN_TOKEN =
            PersistentDataKey.of(Key.key("pheads:pending_prize_spawn"), PersistentDataType.STRING);
    private final KillAttributionTracker killAttributionTracker;
    private final HeadDropRoller headDropRoller;
    private final Consumer<Runnable> nextTick;
    private final Map<EntityDeathEvent, ItemStack> pendingPrizeEffects = new WeakHashMap<>();
    private final Map<String, PendingEffect> pendingSpawns = new HashMap<>();
    private HeadDropConfig config;

    HeadDropListener(HeadDropConfig config, Consumer<Runnable> nextTick) {
        this(config, new KillAttributionTracker(), new HeadDropRoller(), nextTick);
    }

    HeadDropListener(
            HeadDropConfig config,
            KillAttributionTracker killAttributionTracker,
            HeadDropRoller headDropRoller,
            Consumer<Runnable> nextTick) {
        this.config = config;
        this.killAttributionTracker = killAttributionTracker;
        this.headDropRoller = headDropRoller;
        this.nextTick = nextTick;
    }

    void setConfig(HeadDropConfig config) {
        this.config = config;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }

        Block clickedBlock = event.getClickedBlock();
        if (clickedBlock == null || !isBadRespawnPointTrigger(clickedBlock.getType())) {
            return;
        }

        Location sourceLocation = clickedBlock.getLocation().add(0.5D, 0.5D, 0.5D);
        killAttributionTracker.recordBadRespawnPointTrigger(
                new KillAttributionTracker.DamagePoint(
                        clickedBlock.getWorld().getUID(),
                        sourceLocation.getX(),
                        sourceLocation.getY(),
                        sourceLocation.getZ()),
                event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        if (event.isCancelled() || !isPlayerAttributed(event)) {
            return;
        }

        if (event.getEntity() instanceof Player player) {
            handlePlayerDeath(event, player);
            return;
        }

        HeadType headType = HeadType.from(event.getEntityType());
        if (headType == null) {
            return;
        }

        HeadDropRoller.Result result =
                headDropRoller.roll(
                        config.prizeChanceFor(headType),
                        config.chanceFor(headType));

        if (result == HeadDropRoller.Result.PRIZE) {
            ItemStack prize = HeadItemFactory.createPrize(headType, event.getEntity());
            if (config.prizeParticlesEnabled() && config.prizeParticleCount() > 0) {
                // Tag the new item before adding it, not while observing the
                // final death event at MONITOR priority.
                String token = UUID.randomUUID().toString();
                prize.editMeta(meta -> meta.getPersistentDataContainer().set(SPAWN_TOKEN, token));
                pendingPrizeEffects.put(event, prize);
            }
            event.getDrops().add(prize);
        } else if (result == HeadDropRoller.Result.NORMAL) {
            event.getDrops().add(
                    HeadItemFactory.create(headType, event.getEntity()));
        }
    }

    // The final death list determines eligibility, but not whether Paper will
    // actually spawn the item. Arm the corresponding stack for the spawn event.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPrizeDeathFinalized(EntityDeathEvent event) {
        ItemStack prize = pendingPrizeEffects.remove(event);
        if (prize == null) {
            return;
        }
        String token = tokenOf(prize);
        if (token == null) {
            return;
        }
        if (event.isCancelled() || prize.getAmount() != 1
                || !HeadItemFactory.isPrize(prize)
                || event.getDrops().stream().noneMatch(drop -> drop == prize)
                || !config.prizeParticlesEnabled() || config.prizeParticleCount() <= 0) {
            clearToken(prize, token);
            return;
        }
        Location center = event.getEntity().getLocation().clone().add(0.0D, 0.6D, 0.0D);
        ItemStack expected = prize.asOne();
        clearToken(expected, token);
        var effect = new PendingEffect(prize, expected, center, config.prizeParticle(), config.prizeParticleCount());
        pendingSpawns.put(token, effect);
        // Paper's death drop consumer runs synchronously after event dispatch.
        // Expire unspawned items rather than mistaking a later toss for a kill.
        nextTick.accept(() -> {
            pendingSpawns.remove(token, effect);
            clearToken(prize, token);
        });
    }

    // Vanilla skull rendering may ignore glint even with the correct override.
    // A dropped trophy has a visible outline independent of its item model.
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrizeItemSpawn(ItemSpawnEvent event) {
        var item = event.getEntity();
        ItemStack stack = item.getItemStack();
        if (!HeadItemFactory.isHeadMaterial(stack.getType())) {
            return;
        }

        // Strip even an expired or cancelled token; never persist it on
        // an actual collectible. Paper may supply a copy of the death stack.
        String token = tokenOf(stack);
        PendingEffect effect = null;
        if (token != null) {
            effect = pendingSpawns.remove(token);
            clearToken(stack, token);
            item.setItemStack(stack);
        }
        if (event.isCancelled() || !HeadItemFactory.isPrize(stack)) {
            return;
        }
        item.setGlowing(true);

        if (effect != null && stack.getAmount() == 1 && effect.expected().isSimilar(stack)) {
            PendingEffect matched = effect;
            // Wait until the complete spawn dispatch and actual insertion have
            // finished. Later cancellation, removal or stack replacement must
            // not produce particles, and an expiring token cannot fire twice.
            nextTick.accept(() -> {
                if (!event.isCancelled() && item.isValid() && !item.isDead()
                        && item.getItemStack().getAmount() == 1
                        && matched.expected().isSimilar(item.getItemStack())
                        && Objects.equals(matched.center().getWorld(), item.getWorld())) {
                    emitPrizeParticles(matched);
                }
            });
        }
    }

    private static String tokenOf(ItemStack stack) {
        var meta = stack.getItemMeta();
        return meta == null ? null : meta.getPersistentDataContainer().get(SPAWN_TOKEN);
    }

    static void clearToken(ItemStack stack) {
        String token = tokenOf(stack);
        if (token != null) {
            clearToken(stack, token);
        }
    }

    private static void clearToken(ItemStack stack, String token) {
        if (stack.getAmount() > 0 && token.equals(tokenOf(stack))) {
            stack.editMeta(meta -> meta.getPersistentDataContainer().remove(SPAWN_TOKEN));
        }
    }

    void clearPendingEffects() {
        pendingSpawns.forEach((token, effect) -> clearToken(effect.original(), token));
        pendingSpawns.clear();
        pendingPrizeEffects.values().forEach(HeadDropListener::clearToken);
        pendingPrizeEffects.clear();
    }

    private record PendingEffect(ItemStack original, ItemStack expected, Location center, Particle particle, int count) {}

    private boolean isPlayerAttributed(EntityDeathEvent event) {
        Player directKiller = event.getEntity().getKiller();
        UUID directKillerId =
                directKiller == null ? null : directKiller.getUniqueId();

        DamageSource damageSource = event.getDamageSource();
        Entity causingEntity = damageSource.getCausingEntity();
        UUID causingPlayerId =
                causingEntity instanceof Player player
                        ? player.getUniqueId()
                        : null;

        boolean badRespawnPoint =
                DamageType.BAD_RESPAWN_POINT.equals(damageSource.getDamageType());
        KillAttributionTracker.DamagePoint sourcePoint =
                badRespawnPoint
                        ? toDamagePoint(
                                damageSource.getDamageLocation(),
                                event.getEntity().getWorld().getUID())
                        : null;

        return killAttributionTracker.resolvePlayer(
                        directKillerId,
                        causingPlayerId,
                        badRespawnPoint,
                        sourcePoint)
                != null;
    }

    private KillAttributionTracker.DamagePoint toDamagePoint(
            Location location,
            UUID fallbackWorldId) {
        if (location == null) {
            return null;
        }

        UUID worldId =
                location.getWorld() == null
                        ? fallbackWorldId
                        : location.getWorld().getUID();
        return new KillAttributionTracker.DamagePoint(
                worldId,
                location.getX(),
                location.getY(),
                location.getZ());
    }

    private boolean isBadRespawnPointTrigger(Material material) {
        return material == Material.RESPAWN_ANCHOR || Tag.BEDS.isTagged(material);
    }

    private void handlePlayerDeath(EntityDeathEvent event, Player player) {
        if (!config.playerHeadsEnabled()
                || !shouldDrop(config.playerHeadChance())) {
            return;
        }

        ItemStack playerHead = new ItemStack(Material.PLAYER_HEAD);
        playerHead.editMeta(
                SkullMeta.class,
                skullMeta -> skullMeta.setPlayerProfile(player.getPlayerProfile()));
        event.getDrops().add(playerHead);
    }

    private void emitPrizeParticles(PendingEffect effect) {
        effect.center().getWorld().spawnParticle(
                effect.particle(),
                effect.center(),
                effect.count(),
                0.35D,
                0.35D,
                0.35D,
                0.02D,
                null,
                true);
    }

    private boolean shouldDrop(double chancePercent) {
        return DropChance.shouldDrop(
                chancePercent,
                ThreadLocalRandom.current().nextDouble(100.0D));
    }
}
