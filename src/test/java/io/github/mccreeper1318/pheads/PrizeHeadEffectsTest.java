package io.github.mccreeper1318.pheads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

class PrizeHeadEffectsTest {
    private static final String BASE = """
            heads:
              creeper: 100.0
              zombie: 2.5
              skeleton: 2.5
              wither-skeleton: 2.5
              piglin: 2.5
              ender-dragon: 100.0
            player-heads:
              enabled: false
              drop-chance-percent: 100.0
            """;

    private final List<Object[]> particleCalls = new ArrayList<>();
    private final List<Runnable> scheduled = new ArrayList<>();

    private void tick() {
        var tasks = List.copyOf(scheduled);
        scheduled.clear();
        tasks.forEach(Runnable::run);
    }

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private HeadDropListener listener(double prizeChance, boolean enabled, int count, double roll)
            throws Exception {
        HeadDropConfig config = HeadDropConfig.parse(BASE + """
                prize-heads:
                  chances:
                    creeper: %s
                  particles:
                    enabled: %s
                    type: END_ROD
                    count: %s
                """.formatted(prizeChance, enabled, count));
        return new HeadDropListener(config, new KillAttributionTracker(),
                new HeadDropRoller(() -> roll), scheduled::add);
    }

    private EntityDeathEvent death(boolean playerAttributed) {
        return death(playerAttributed, EntityType.CREEPER);
    }

    private EntityDeathEvent death(boolean playerAttributed, EntityType type) {
        UUID worldId = UUID.randomUUID();
        World world = proxy(World.class, (method, args) -> switch (method) {
            case "spawnParticle" -> {
                particleCalls.add(args);
                yield null;
            }
            case "getUID" -> worldId;
            default -> null;
        });
        UUID killerId = UUID.randomUUID();
        Player killer = proxy(Player.class, (method, args) ->
                method.equals("getUniqueId") ? killerId : null);
        LivingEntity mob = proxy(LivingEntity.class, (method, args) -> switch (method) {
            case "getType" -> type;
            case "getKiller" -> playerAttributed ? killer : null;
            case "getLocation" -> new Location(world, 10, 64, 20);
            case "getWorld" -> world;
            default -> null;
        });
        DamageSource source = proxy(DamageSource.class, (method, args) -> switch (method) {
            case "getCausingEntity" -> playerAttributed ? killer : null;
            case "getDamageType" -> DamageType.GENERIC;
            default -> null;
        });
        return new EntityDeathEvent(mob, source, new ArrayList<>());
    }

    @Test
    void frostbiteUsesNormalAndPrizeRollsOnlyForEligiblePlayerKills() throws Exception {
        for (boolean prize : List.of(false, true)) {
            HeadDropConfig config = HeadDropConfig.parse(BASE.replace("  creeper: 100.0\n",
                    "  creeper: 100.0\n  frostbite: 100.0\n") + """
                    prize-heads:
                      chances:
                        frostbite: %s
                      particles:
                        enabled: false
                    """.formatted(prize ? 100.0 : 0.0));
            HeadDropListener listener = new HeadDropListener(config, new KillAttributionTracker(),
                    new HeadDropRoller(() -> 0.0), scheduled::add);
            EntityDeathEvent killed = death(true, EntityType.FROSTBITE);
            listener.onEntityDeath(killed);
            listener.onPrizeDeathFinalized(killed);
            assertEquals(1, killed.getDrops().size());
            ItemStack item = killed.getDrops().getFirst();
            assertEquals(org.bukkit.Material.PLAYER_HEAD, item.getType());
            assertEquals(prize, HeadItemFactory.isPrize(item));
            var meta = (org.bukkit.inventory.meta.SkullMeta) item.getItemMeta();
            assertEquals(HeadType.FROSTBITE.textureUrl(),
                    meta.getPlayerProfile().getTextures().getSkin().toExternalForm());
            EntityDeathEvent ineligible = death(false, EntityType.FROSTBITE);
            listener.onEntityDeath(ineligible);
            listener.onPrizeDeathFinalized(ineligible);
            assertTrue(ineligible.getDrops().isEmpty());
        }
        assertTrue(particleCalls.isEmpty());
    }

    @Test
    void eligiblePrizeEmitsOneForcedConfiguredBurstAfterSuccessfulSpawn() throws Exception {
        HeadDropListener listener = listener(100.0, true, 20, 0.0);
        EntityDeathEvent event = death(true);
        listener.onEntityDeath(event);
        assertTrue(particleCalls.isEmpty());
        assertEquals(1, event.getDrops().size());
        assertTrue(HeadItemFactory.isPrize(event.getDrops().getFirst()));
        listener.onPrizeDeathFinalized(event);
        listener.onPrizeDeathFinalized(event);
        assertTrue(particleCalls.isEmpty());
        // Paper copies the stack from the death list for the item entity.
        ItemStack marked = event.getDrops().getFirst().clone();
        Spawn spawned = spawn(marked, event.getEntity().getWorld());
        ItemStack ordinaryTrophy = HeadItemFactory.createPrize(HeadType.CREEPER);
        listener.onPrizeItemSpawn(spawn(ordinaryTrophy, event.getEntity().getWorld()).event());
        listener.onPrizeItemSpawn(spawned.event());
        assertTrue(spawned.glowing().get());
        assertTrue(spawned.stack().get().isSimilar(ordinaryTrophy));
        assertNull(spawned.stack().get().getItemMeta().getPersistentDataContainer()
                .get(HeadDropListener.SPAWN_TOKEN));
        listener.onPrizeItemSpawn(spawned.event()); // same token cannot fire twice
        assertTrue(particleCalls.isEmpty());
        tick();
        assertEquals(1, particleCalls.size());
        Object[] args = particleCalls.getFirst();
        assertEquals(Particle.END_ROD, args[0]);
        Location center = (Location) args[1];
        assertEquals(10.0, center.getX());
        assertEquals(64.6, center.getY(), 0.0001);
        assertEquals(20.0, center.getZ());
        assertEquals(20, args[2]);
        assertEquals(true, args[8]);
    }

    @Test
    void noBurstForNormalUnattributedCancelledOrRemovedDrops() throws Exception {
        HeadDropListener normal = listener(0.0, true, 20, 0.0);
        EntityDeathEvent normalDeath = death(true);
        normal.onEntityDeath(normalDeath);
        normal.onPrizeDeathFinalized(normalDeath);
        assertEquals(1, normalDeath.getDrops().size());
        assertFalse(HeadItemFactory.isPrize(normalDeath.getDrops().getFirst()));

        HeadDropListener prize = listener(100.0, true, 20, 0.0);
        EntityDeathEvent unattributed = death(false);
        prize.onEntityDeath(unattributed);
        prize.onPrizeDeathFinalized(unattributed);
        assertTrue(unattributed.getDrops().isEmpty());

        EntityDeathEvent cancelled = death(true);
        prize.onEntityDeath(cancelled);
        cancelled.setCancelled(true);
        prize.onPrizeDeathFinalized(cancelled);

        EntityDeathEvent removed = death(true);
        prize.onEntityDeath(removed);
        removed.getDrops().clear();
        prize.onPrizeDeathFinalized(removed);
        tick();
        assertTrue(particleCalls.isEmpty());
    }

    @Test
    void disabledAndZeroCountEffectsRemainSilent() throws Exception {
        for (HeadDropListener listener : List.of(
                listener(100.0, false, 20, 0.0), listener(100.0, true, 0, 0.0))) {
            EntityDeathEvent event = death(true);
            listener.onEntityDeath(event);
            listener.onPrizeDeathFinalized(event);
            assertEquals(1, event.getDrops().size());
            assertTrue(HeadItemFactory.isPrize(event.getDrops().getFirst()));
            listener.onPrizeItemSpawn(spawn(event.getDrops().getFirst().clone(), event.getEntity().getWorld()).event());
            tick();
        }
        assertTrue(particleCalls.isEmpty());
    }

    @Test
    void onlyPrizeItemSpawnsReceiveGlowOutline() throws Exception {
        HeadDropListener listener = listener(100.0, true, 20, 0.0);
        for (HeadType type : List.of(HeadType.CREEPER, HeadType.PIG)) {
            assertTrue(glows(listener, HeadItemFactory.createPrize(type), false));
            assertFalse(glows(listener, HeadItemFactory.create(type), false));
            assertFalse(glows(listener, HeadItemFactory.createPrize(type), true));
        }
        assertTrue(particleCalls.isEmpty());
    }

    @Test
    void cancelledRemovedReplacedAndExpiredSpawnsDoNotEmitParticles() throws Exception {
        for (String outcome : List.of("cancel-before", "cancel-after", "removed", "replaced", "expired")) {
            HeadDropListener listener = listener(100.0, true, 20, 0.0);
            EntityDeathEvent death = death(true);
            listener.onEntityDeath(death);
            listener.onPrizeDeathFinalized(death);
            Spawn spawn = spawn(death.getDrops().getFirst().clone(), death.getEntity().getWorld());
            if (outcome.equals("expired")) {
                tick();
            }
            if (outcome.equals("cancel-before")) {
                spawn.event().setCancelled(true);
            }
            listener.onPrizeItemSpawn(spawn.event());
            switch (outcome) {
                case "cancel-after" -> spawn.event().setCancelled(true);
                case "removed" -> spawn.valid().set(false);
                case "replaced" -> spawn.stack().set(HeadItemFactory.createPrize(HeadType.PIG));
                default -> {}
            }
            tick();
            assertTrue(particleCalls.isEmpty(), outcome);
            assertNull(spawn.stack().get().getItemMeta().getPersistentDataContainer()
                    .get(HeadDropListener.SPAWN_TOKEN), outcome);
            assertNull(death.getDrops().getFirst().getItemMeta().getPersistentDataContainer()
                    .get(HeadDropListener.SPAWN_TOKEN), outcome);
        }
    }

    private boolean glows(HeadDropListener listener, ItemStack stack, boolean cancelled) {
        Spawn spawn = spawn(stack, null);
        spawn.event().setCancelled(cancelled);
        listener.onPrizeItemSpawn(spawn.event());
        return spawn.glowing().get();
    }

    private record Spawn(ItemSpawnEvent event, AtomicReference<ItemStack> stack,
                         AtomicBoolean valid, AtomicBoolean glowing) {}

    private Spawn spawn(ItemStack initial, World world) {
        var stack = new AtomicReference<>(initial);
        var valid = new AtomicBoolean(true);
        var glowing = new AtomicBoolean();
        Item item = proxy(Item.class, (method, args) -> switch (method) {
            case "getItemStack" -> stack.get();
            case "setItemStack" -> { stack.set((ItemStack) args[0]); yield null; }
            case "getLocation" -> new Location(world, 10, 64, 20);
            case "getWorld" -> world;
            case "isValid" -> valid.get();
            case "isDead" -> !valid.get();
            case "setGlowing" -> { glowing.set((Boolean) args[0]); yield null; }
            default -> null;
        });
        return new Spawn(new ItemSpawnEvent(item), stack, valid, glowing);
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
