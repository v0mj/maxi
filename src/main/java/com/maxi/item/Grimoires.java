package com.maxi.item;

import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.PathType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Shared grimoire behaviour: reading effects, the first-find announcement, the blank grimoire's roll. */
public final class Grimoires {
	private Grimoires() {}

	/** Set on a grimoire stack the first time it lands in a player's inventory (so the find is announced once). */
	private static final String FOUND = "maxi_found";

	/** Which path a blank grimoire turns into: one the reader does not walk yet, weighted by the path's rarity. */
	public static PathType roll(RandomSource r, MagicData d) {
		int total = 0;
		for (PathType p : PathType.values()) if (!d.has(p)) total += GrimoireTier.of(p).weight;
		int x = r.nextInt(Math.max(1, total));
		for (PathType p : PathType.values()) {
			if (d.has(p)) continue;
			x -= GrimoireTier.of(p).weight;
			if (x < 0) return p;
		}
		return PathType.EARTH;
	}

	private static Vector3f rgb(int c) { return new Vector3f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f); }

	/** One tick of reading a grimoire: glyphs fly into the open book, pages turn, a chime as it finishes. */
	public static void readingTick(Level level, LivingEntity e, int color, int t, int total) {
		if (level.isClientSide) {
			Vec3 look = e.getLookAngle();
			Vec3 book = e.getEyePosition().add(look.x * 0.8, -0.5, look.z * 0.8);
			RandomSource r = level.random;
			int n = 1 + t * 3 / total;
			for (int i = 0; i < n; i++)
				level.addParticle(ParticleTypes.ENCHANT, book.x, book.y, book.z, (r.nextDouble() - 0.5) * 1.6, r.nextDouble() * 0.9, (r.nextDouble() - 0.5) * 1.6);
			if (t % 3 == 0)
				level.addParticle(new DustParticleOptions(rgb(color), 0.35f), book.x + (r.nextDouble() - 0.5) * 0.4, book.y + 0.15, book.z + (r.nextDouble() - 0.5) * 0.4, 0, 0.02, 0);
			return;
		}
		if (t % 8 == 0) level.playSound(null, e.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.8f + t * 0.01f);
		if (t == total - 8) level.playSound(null, e.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2f, 0.7f);
	}

	/** The path's own sound when its grimoire awakens it (on top of the shared one). */
	public static SoundEvent awakenSound(PathType p) {
		return switch (p) {
			case EARTH -> SoundEvents.ANVIL_LAND;
			case BLOOD -> SoundEvents.WARDEN_HEARTBEAT;
			case NECRO -> SoundEvents.SOUL_ESCAPE.value();
			case ALCHEMY -> SoundEvents.BREWING_STAND_BREW;
			case NATURE -> SoundEvents.FLOWERING_AZALEA_PLACE;
			case TIME -> SoundEvents.BELL_RESONATE;
			case LIGHT -> SoundEvents.BEACON_ACTIVATE;
			case BONE -> SoundEvents.SKELETON_AMBIENT;
			case FATE -> SoundEvents.BELL_RESONATE; // played at 0.9 pitch by the caller; deep and quiet enough
			case MIRROR -> SoundEvents.AMETHYST_BLOCK_RESONATE; // a bright ring, like a struck mirror
		};
	}

	/**
	 * Announce a grimoire the first time a player holds it: every find gets a chime, glyphs and a line above the hotbar;
	 * rare and legendary ones a title on screen and a message to the whole server.
	 */
	public static void discover(ServerPlayer p, ItemStack stack, GrimoireTier tier, PathType path) {
		if (stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(FOUND)) return;
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(FOUND, true));
		if (p.isCreative() || p.isSpectator()) return;
		ServerLevel l = p.serverLevel();
		Vec3 c = p.position();
		Component name = stack.getHoverName();
		l.sendParticles(ParticleTypes.ENCHANT, c.x, c.y + 1.2, c.z, 40, 0.6, 0.8, 0.6, 1.0);
		l.sendParticles(new DustParticleOptions(rgb(path.color), 1.1f), c.x, c.y + 1, c.z, 24, 0.5, 0.7, 0.5, 0);
		l.playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.9f);
		l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5f, 1f);
		if (tier.ordinal() < GrimoireTier.RARE.ordinal()) {
			p.displayClientMessage(Component.translatable("msg.maxi.grimoire.found", name), true);
			return;
		}
		p.connection.send(new ClientboundSetTitlesAnimationPacket(8, 50, 20));
		p.connection.send(new ClientboundSetTitleTextPacket(name));
		p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("title.maxi.grimoire.found", Component.translatable(tier.key())).withColor(tier.color)));
		p.server.getPlayerList().broadcastSystemMessage(Component.translatable("msg.maxi.grimoire.discovered", p.getDisplayName(), stack.getDisplayName()).withColor(tier.color), false);
		l.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 1, c.z, 30, 0.3, 0.6, 0.3, 0.12);
		l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5f, 0.9f);
		if (tier == GrimoireTier.LEGENDARY) {
			Fx.pathAwaken(l, p, path);
			p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
			l.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2f, 1.4f);
		} else {
			l.playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.2f, 0.8f);
		}
	}
}
