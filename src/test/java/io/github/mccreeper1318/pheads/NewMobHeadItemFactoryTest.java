package io.github.mccreeper1318.pheads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.bukkit.Material;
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
