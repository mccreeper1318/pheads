package io.github.mccreeper1318.pheads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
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
                new HeadDropRoller(() -> roll));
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
                    new HeadDropRoller(() -> 0.0));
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
    void eligiblePrizeEmitsOneForcedConfiguredBurstAtFinalDeath() throws Exception {
        HeadDropListener listener = listener(100.0, true, 20, 0.0);
        EntityDeathEvent event = death(true);
        listener.onEntityDeath(event);
        assertTrue(particleCalls.isEmpty());
        assertEquals(1, event.getDrops().size());
        assertTrue(HeadItemFactory.isPrize(event.getDrops().getFirst()));
        listener.onPrizeDeathFinalized(event);
        listener.onPrizeDeathFinalized(event);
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

    private boolean glows(HeadDropListener listener, ItemStack stack, boolean cancelled) {
        AtomicBoolean glowing = new AtomicBoolean();
        Item item = proxy(Item.class, (method, args) -> switch (method) {
            case "getItemStack" -> stack;
            case "setGlowing" -> {
                glowing.set((Boolean) args[0]);
                yield null;
            }
            default -> null;
        });
        ItemSpawnEvent event = new ItemSpawnEvent(item);
        event.setCancelled(cancelled);
        listener.onPrizeItemSpawn(event);
        return glowing.get();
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
