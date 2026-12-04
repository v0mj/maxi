package com.maxi.paths.wind;

import com.maxi.Config;
import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.Skills;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The Wind path's hidden secrets (Skills.HIDDEN): they show as "???" in the tree and awaken through a deed, never by points or a
 * scroll. The server watches for the deeds:
 * <ul>
 *   <li><b>Schallbruch</b> (wind_sonic): momentum held at 100 for 10 s in a row (Wind.tick counts it).</li>
 *   <li><b>Sturmkrone</b> (wind_crown): Atemraub cast while it thunders, above Y 200 ({@link #onBreathCast}, called by Atemraub).</li>
 * </ul>
 */
public final class WindSecrets {
	private WindSecrets() {}

	/** Jade dust for the awakening ring. */
	private static final DustParticleOptions JADE = new DustParticleOptions(new Vector3f(0x3F / 255f, 0xCF / 255f, 0xA0 / 255f), 1.4f);
	private static final DustParticleOptions PALE = new DustParticleOptions(new Vector3f(0xA8 / 255f, 0xF0 / 255f, 0xD8 / 255f), 1.0f);

	/**
	 * Awakens a hidden secret: unlock, put it on a free bar slot, sync, a title on screen, a ringing sound and a jade ring. Only for
	 * wind walkers; nothing happens when it is already known.
	 */
	public static void awaken(ServerPlayer p, String id) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.WIND) || d.unlocked.contains(id) || Skills.node(id) == null) return;
		d.unlocked.add(id);
		if (Skills.get(id) != null) for (int i = 0; i < 5; i++) if (d.bar[i] == null) { d.bar[i] = id; break; }
		d.dirty = true;
		MagicState.sync(p);
		com.maxi.magic.MaxiAdvancements.award(p, id);

		p.connection.send(new ClientboundSetTitlesAnimationPacket(8, 50, 20));
		p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.maxi.wind.secret").withColor(PathType.WIND.color)));
		p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("skill.maxi." + id).withStyle(ChatFormatting.WHITE)));
		p.sendSystemMessage(Component.translatable("msg.maxi.wind.secret", Component.translatable("skill.maxi." + id)).withColor(PathType.WIND.color));

		ServerLevel l = p.serverLevel();
		Vec3 c = p.position();
		// wind.secret layers a bell and a breeze charge; a long howl under it, the air turning round the walker
		Wind.sound(l, c, com.maxi.registry.ModSounds.WIND_SECRET, 1f, 1f);
		Wind.sound(l, c, com.maxi.registry.ModSounds.WIND_HOWL, 0.6f, 1.1f);
		// the wind rises round the body in a spiral of leaves (the rings below turn as they widen)
		for (int i = 0; i < 16; i++) {
			double a = i * Mth.TWO_PI / 16, h = i * 0.14;
			Fx.moving(l, new com.maxi.fx.GlowOptions(com.maxi.registry.ModParticles.WIND_LEAF, WindFxEntity.PAINTED, 1.2f, 40, -0.02f),
					c.add(Math.cos(a) * 1.1, h, Math.sin(a) * 1.1), new Vec3(-Math.sin(a) * 0.15, 0.12, Math.cos(a) * 0.15));
		}
		l.sendParticles(new com.maxi.fx.GlowOptions(com.maxi.registry.ModParticles.WIND_RING, WindFxEntity.PAINTED, 3.5f, 16, 0f), c.x, c.y + 0.15, c.z, 0, 0, 1, 0, 1.0);
		for (int ring = 0; ring < 3; ring++) {
			double r = 1.0 + ring * 0.7, y = 0.1 + ring * 0.5;
			for (int i = 0; i < 32; i++) {
				double a = i * Mth.TWO_PI / 32;
				Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
				// tangential push: the ring turns as it widens
				Fx.moving(l, ring == 1 ? PALE : JADE, c.add(dir.scale(r)).add(0, y, 0), new Vec3(-dir.z * 0.15 + dir.x * 0.08, 0.04, dir.x * 0.15 + dir.z * 0.08));
			}
		}
		Fx.send(l, ParticleTypes.GUST, c.add(0, 1, 0), 1, 0, 0);
		Fx.send(l, ParticleTypes.CLOUD, c.add(0, 0.2, 0), 12, 1.0, 0.04);
	}

	/** Atemraub was cast (Task 3 calls this): while it thunders and the caster stands above Y 200, Sturmkrone awakens. */
	public static void onBreathCast(ServerPlayer p) {
		if (p.serverLevel().isThundering() && p.getY() > Config.dmg("wind_crown_deed_y")) awaken(p, "wind_crown");
	}
}
