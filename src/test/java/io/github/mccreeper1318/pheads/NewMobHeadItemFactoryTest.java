package io.github.mccreeper1318.pheads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.lang.reflect.Proxy;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.SulfurCube;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

class NewMobHeadItemFactoryTest {

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void createsNormalAndPrizeFrostbiteWithSamePinnedProfile() {
        ItemStack normal = HeadItemFactory.create(HeadType.FROSTBITE);
        ItemStack prize = HeadItemFactory.createPrize(HeadType.FROSTBITE);
        for (ItemStack item : java.util.List.of(normal, prize)) {
            assertEquals(Material.PLAYER_HEAD, item.getType());
            SkullMeta meta = (SkullMeta) item.getItemMeta();
            assertNotNull(meta.getPlayerProfile());
            assertEquals(HeadItemFactory.profileIdFor(HeadType.FROSTBITE),
                    meta.getPlayerProfile().getUniqueId());
            assertEquals(HeadType.FROSTBITE.textureUrl(),
                    meta.getPlayerProfile().getTextures().getSkin().toExternalForm());
        }
        assertFalse(HeadItemFactory.isPrize(normal));
        assertTrue(HeadItemFactory.isPrize(prize));
        assertEquals(HeadType.FROSTBITE, HeadItemFactory.prizeType(prize));
        assertTrue(prize.getItemMeta().getEnchantmentGlintOverride());
    }

    @Test
    void sulfurCubeAbsorbedBlocksDoNotChangeCanonicalHeadOrPrize() {
        HeadType type = HeadType.SULFUR_CUBE;
        assertEquals(type, HeadType.from(EntityType.SULFUR_CUBE));
        ItemStack canonicalNormal = HeadItemFactory.create(type);
        ItemStack canonicalPrize = HeadItemFactory.createPrize(type);
        for (Material absorbed : List.of(Material.AIR, Material.BLUE_ICE,
                Material.PACKED_ICE, Material.MAGMA_BLOCK, Material.OAK_PLANKS)) {
            SulfurCube cube = (SulfurCube) Proxy.newProxyInstance(
                    SulfurCube.class.getClassLoader(), new Class<?>[]{SulfurCube.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getEquipped" -> absorbed == Material.AIR
                                ? ItemStack.empty() : new ItemStack(absorbed);
                        case "getType" -> EntityType.SULFUR_CUBE;
                        case "toString" -> "Sulfur Cube test proxy";
                        default -> null;
                    });
            org.junit.jupiter.api.Assertions.assertNull(HeadVariantResolver.resolve(cube, type));
            ItemStack normal = HeadItemFactory.create(type, cube);
            ItemStack prize = HeadItemFactory.createPrize(type, cube);
            assertFalse(HeadItemFactory.isPrize(normal));
            assertTrue(HeadItemFactory.isPrize(prize));
            assertEquals(type, HeadItemFactory.prizeType(prize));
            assertTrue(prize.getItemMeta().getEnchantmentGlintOverride());
            for (ItemStack head : List.of(canonicalNormal, canonicalPrize, normal, prize)) {
                assertEquals(Material.PLAYER_HEAD, head.getType());
                SkullMeta meta = (SkullMeta) head.getItemMeta();
                assertNotNull(meta.getPlayerProfile());
                assertEquals(HeadItemFactory.profileIdFor(type),
                        meta.getPlayerProfile().getUniqueId());
                assertEquals(type.textureUrl(),
                        meta.getPlayerProfile().getTextures().getSkin().toExternalForm());
            }
            assertEquals(canonicalNormal.getItemMeta().displayName(), normal.getItemMeta().displayName());
            assertEquals(canonicalPrize.getItemMeta().displayName(), prize.getItemMeta().displayName());
            assertEquals(canonicalPrize.getItemMeta().lore(), prize.getItemMeta().lore());
        }
    }

    @Test
    void createsNewCustomHeadWithPinnedProfile() {
        ItemStack item = HeadItemFactory.create(HeadType.HAPPY_GHAST);

        assertEquals(Material.PLAYER_HEAD, item.getType());
        SkullMeta skullMeta = (SkullMeta) item.getItemMeta();
        assertNotNull(skullMeta.getPlayerProfile());
        assertEquals(
                HeadItemFactory.profileIdFor(HeadType.HAPPY_GHAST),
                skullMeta.getPlayerProfile().getUniqueId());
    }
}
