package io.github.mccreeper1318.pheads;

import com.google.gson.Gson;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerTextures;

/**
 * Versioned trophy data independent of the server's item serializer. Keep a
 * raw item snapshot as well so other item components survive when supported.
 */
record PrizeHeadSnapshot(
        int version,
        String mobKey,
        String name,
        List<String> lore,
        Boolean glint,
        String profileId,
        String skin,
        String skinModel,
        String rawItem) {

    private static final Gson GSON = new Gson();
    private static final GsonComponentSerializer COMPONENTS = GsonComponentSerializer.gson();
    private static final int VERSION = 1;

    static byte[] capture(ItemStack item) {
        HeadType type = HeadItemFactory.prizeType(item);
        if (type == null) {
            throw new IllegalArgumentException("Item is not a recognized Prize Head");
        }
        var meta = item.getItemMeta();
        String profileId = null;
        String skin = null;
        String skinModel = null;
        if (type.customTextured()) {
            var profile = ((SkullMeta) meta).getPlayerProfile();
            if (profile == null || profile.getId() == null || profile.getTextures().getSkin() == null) {
                throw new IllegalArgumentException("Prize Head profile is missing its texture or ID");
            }
            profileId = profile.getId().toString();
            skin = profile.getTextures().getSkin().toExternalForm();
            textureUrl(skin);
            skinModel = profile.getTextures().getSkinModel().name();
        }
        String raw = null;
        try {
            ItemStack single = item.asOne();
            HeadDropListener.clearToken(single);
            raw = Base64.getEncoder().encodeToString(single.serializeAsBytes());
        } catch (RuntimeException ignored) {
            // Essential trophy fields can still be stored independently.
        }
        var snapshot = new PrizeHeadSnapshot(VERSION, type.configKey(),
                meta.hasDisplayName() ? COMPONENTS.serialize(meta.displayName()) : null,
                meta.hasLore() ? meta.lore().stream().map(COMPONENTS::serialize).toList() : null,
                meta.hasEnchantmentGlintOverride() ? meta.getEnchantmentGlintOverride() : null,
                profileId, skin, skinModel, raw);
        return GSON.toJson(snapshot).getBytes(StandardCharsets.UTF_8);
    }

    static ItemStack restore(byte[] encoded, Material expected) {
        PrizeHeadSnapshot snapshot = GSON.fromJson(
                new String(encoded, StandardCharsets.UTF_8), PrizeHeadSnapshot.class);
        if (snapshot == null || snapshot.version != VERSION || snapshot.mobKey == null) {
            return null;
        }
        HeadType type = null;
        for (HeadType candidate : HeadType.values()) {
            if (candidate.configKey().equals(snapshot.mobKey) && candidate.material() == expected) {
                type = candidate;
                break;
            }
        }
        if (type == null) {
            return null;
        }

        // Prefer the raw item if it decoded correctly, but never depend on it
        // for trophy identity, presentation or custom appearance.
        ItemStack restored = snapshot.decodeRaw(type);
        if (restored == null) {
            restored = HeadItemFactory.createPrize(type);
        }
        UUID id = type.customTextured() ? UUID.fromString(snapshot.profileId) : null;
        URL url = type.customTextured() ? textureUrl(snapshot.skin) : null;
        PlayerTextures.SkinModel model = type.customTextured()
                ? PlayerTextures.SkinModel.valueOf(snapshot.skinModel) : null;

        restored.editMeta(meta -> {
            meta.displayName(snapshot.name == null ? null : COMPONENTS.deserialize(snapshot.name));
            meta.lore(snapshot.lore == null ? null
                    : snapshot.lore.stream().map(COMPONENTS::deserialize).toList());
            meta.setEnchantmentGlintOverride(snapshot.glint);
            if (meta instanceof SkullMeta skull && id != null) {
                var profile = skull.getPlayerProfile();
                if (profile == null || !id.equals(profile.getId())) {
                    profile = Bukkit.createProfile(id);
                }
                var textures = profile.getTextures();
                if (!sameTexture(url, textures.getSkin()) || textures.getSkinModel() != model) {
                    textures.setSkin(url, model);
                    profile.setTextures(textures);
                }
                skull.setPlayerProfile(profile);
            }
        });
        HeadDropListener.clearToken(restored);
        return restored;
    }

    private ItemStack decodeRaw(HeadType type) {
        if (rawItem == null) {
            return null;
        }
        try {
            ItemStack decoded = ItemStack.deserializeBytes(Base64.getDecoder().decode(rawItem));
            return decoded.getAmount() == 1 && HeadItemFactory.prizeType(decoded) == type
                    ? decoded : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    // URL.equals can perform DNS resolution; compare the stored URL text instead.
    static boolean sameTexture(URL first, URL second) {
        return Objects.equals(first == null ? null : first.toExternalForm(),
                second == null ? null : second.toExternalForm());
    }

    private static URL textureUrl(String value) {
        URI uri = URI.create(value);
        if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                || !"textures.minecraft.net".equalsIgnoreCase(uri.getHost())
                || uri.getUserInfo() != null || uri.getPort() != -1
                || uri.getQuery() != null || uri.getFragment() != null
                || uri.getPath() == null || !uri.getPath().matches("/texture/[0-9a-fA-F]+")) {
            throw new IllegalArgumentException("Invalid Prize Head texture URL");
        }
        try {
            return uri.toURL();
        } catch (MalformedURLException exception) {
            throw new IllegalArgumentException("Invalid Prize Head texture URL", exception);
        }
    }
}
