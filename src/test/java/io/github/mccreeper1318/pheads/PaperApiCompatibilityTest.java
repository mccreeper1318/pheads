package io.github.mccreeper1318.pheads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.event.block.BlockBreakBlockEvent;
import io.papermc.paper.persistence.PersistentDataKey;
import io.papermc.paper.persistence.PersistentDataContainerView;
import org.bukkit.block.Skull;
import org.bukkit.block.BlockState;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.persistence.PersistentDataContainer;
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
        assertNotNull(World.class.getMethod("spawnParticle", Particle.class, Location.class,
                int.class, double.class, double.class, double.class, double.class, Object.class, boolean.class));
    }

    @Test
    void typedPersistentDataAndPlacedSkullContractsAreAvailable() throws NoSuchMethodException {
        assertNotNull(PersistentDataContainer.class.getMethod("set", PersistentDataKey.class, Object.class));
        assertNotNull(PersistentDataContainer.class.getMethod("remove", PersistentDataKey.class));
        assertNotNull(PersistentDataContainerView.class.getMethod("get", PersistentDataKey.class));
        assertEquals(PlayerProfile.class, Skull.class.getMethod("getPlayerProfile").getReturnType());
        assertNotNull(Skull.class.getMethod("customName"));
        assertEquals(BlockState.class, BlockDropItemEvent.class.getMethod("getBlockState").getReturnType());
        assertNotNull(BlockBreakBlockEvent.class.getMethod("getDrops"));
        assertNotNull(ItemSpawnEvent.class.getMethod("isCancelled"));
        assertNotNull(ItemStack.class.getMethod("serializeAsBytes"));
        assertNotNull(ItemStack.class.getMethod("deserializeBytes", byte[].class));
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
