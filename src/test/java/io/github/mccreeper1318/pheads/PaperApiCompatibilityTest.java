package io.github.mccreeper1318.pheads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.SulfurCube;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.meta.SkullMeta;
import org.junit.jupiter.api.Test;

class PaperApiCompatibilityTest {

    @Test
    void skullProfileContractUsedByPHeadsIsAvailable() throws NoSuchMethodException {
        assertNotNull(SkullMeta.class.getMethod("setPlayerProfile", PlayerProfile.class));
        assertEquals(PlayerProfile.class, Player.class.getMethod("getPlayerProfile").getReturnType());
    }

    @Test
    void deathAttributionDamageSourceContractIsAvailable() throws NoSuchMethodException {
        assertEquals(DamageSource.class, EntityDeathEvent.class.getMethod("getDamageSource").getReturnType());
        assertNotNull(DamageSource.class.getMethod("getCausingEntity"));
        assertNotNull(DamageSource.class.getMethod("getDamageLocation"));
        assertNotNull(DamageSource.class.getMethod("getDamageType"));
    }

    @Test
    void paperTwentySixFourAndPrizePresentationContractsAreAvailable() throws NoSuchMethodException {
        assertEquals("FROSTBITE", EntityType.valueOf("FROSTBITE").name());
        assertNotNull(ItemMeta.class.getMethod("setEnchantmentGlintOverride", Boolean.class));
        assertNotNull(World.class.getMethod("spawnParticle", Particle.class, Location.class,
                int.class, double.class, double.class, double.class, double.class));
    }

    @Test
    void coldSulfurCubeApiContractIsAvailable() throws NoSuchMethodException, NoSuchFieldException {
        assertEquals(SulfurCube.Archetype.class,
                SulfurCube.Archetype.class.getField("COLD").getType());
        assertEquals(ItemStack.class, SulfurCube.class.getMethod("getEquipped").getReturnType());
    }

    @Test
    void keyedVariantContractIsAvailable() throws NoSuchMethodException {
        assertNotNull(Keyed.class.getMethod("getKey"));
    }
}
