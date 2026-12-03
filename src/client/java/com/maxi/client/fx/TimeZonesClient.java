package com.maxi.client.fx;

import com.maxi.net.Net;
import com.maxi.paths.time.TimeZones;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.Entity;

/**
 * The client's copy of the time zones (Net.TimeZonesS2C into {@link TimeZones#CLIENT}) and what hangs on it: the zones follow their
 * entity, end on their own clock if the server's message got lost, and are dropped with the level. The rules themselves (which entity
 * is stopped or slow) are TimeZones'; the hooks are ClientLevelTimeMixin (entity ticks), LevelRendererTimeMixin (smooth drawing),
 * ParticleEngineMixin (particles), BlockEntity ticks (LevelTimeMixin) and the input mixins (TimeInputMixin, TimeMinecraftMixin,
 * TimePlayerMixin) for the local player.
 */
public final class TimeZonesClient {
	private TimeZonesClient() {}

	private static ClientLevel lastLevel;

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(Net.TimeZonesS2C.TYPE, (m, c) -> apply(m));
		ClientTickEvents.START_CLIENT_TICK.register(TimeZonesClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> clear());
		ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> clear());
	}

	private static void clear() {
		TimeZones.CLIENT.clear();
		lastLevel = null;
	}

	private static void apply(Net.TimeZonesS2C m) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) return;
		TimeZones.CLIENT.removeIf(z -> z.id == m.id());
		if (m.remove()) return;
		TimeZones.CLIENT.add(new TimeZones.Zone(m.id(), level, m.x(), m.y(), m.z(), m.radius(), m.rate(), m.end(), m.caster(), m.follow(), m.single(), null, 1f, false));
	}

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (TimeZones.CLIENT.isEmpty()) { lastLevel = level; return; }
		// a new level (dimension change, respawn): the server tells again what is near
		if (level == null || level != lastLevel) { TimeZones.CLIENT.clear(); lastLevel = level; return; }
		long now = level.getGameTime();
		for (int i = TimeZones.CLIENT.size() - 1; i >= 0; i--) {
			TimeZones.Zone z = TimeZones.CLIENT.get(i);
			if (now > z.end + 10) { TimeZones.CLIENT.remove(i); continue; } // the server's end message was lost
			Entity f = z.follow >= 0 ? level.getEntity(z.follow) : z.single >= 0 ? level.getEntity(z.single) : null;
			if (f != null && !f.isRemoved()) { z.x = f.getX(); z.y = f.getY(); z.z = f.getZ(); }
		}
	}

	/** Is the local player held in stopped time (cannot walk, strike or use)? */
	public static boolean localStopped() {
		if (TimeZones.CLIENT.isEmpty()) return false;
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && TimeZones.rate(mc.player) <= 0f;
	}

	/** The rate the local player lives at (their own walking is scaled by it in a slow zone). */
	public static float localRate() {
		if (TimeZones.CLIENT.isEmpty()) return 1f;
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null ? 1f : TimeZones.rate(mc.player);
	}

	/** A particle that is in stopped time hangs still, one in slow time crawls (skips ticks like an entity does). The Time path's own particles are timeless. */
	public static boolean skipParticle(Particle p) {
		if (TimeZones.CLIENT.isEmpty()) return false;
		TimeParticleAccess a = (TimeParticleAccess) p;
		if (a.maxi$timeless()) return false;
		float r = TimeZones.rateAt(TimeZones.CLIENT, a.maxi$x(), a.maxi$y(), a.maxi$z());
		if (r >= 1f) { a.maxi$acc(0f); return false; }
		if (r > 0f) {
			float acc = a.maxi$acc() + r;
			if (acc >= 1f) { a.maxi$acc(acc - 1f); return false; }
			a.maxi$acc(acc);
		}
		a.maxi$still();
		return true;
	}

	/** Wraps a particle factory so what it makes is timeless (TIME_CRACKLE and TIME_SHARD: the dome's own effects keep moving inside it). */
	public static <T extends ParticleOptions> ParticleProvider<T> timeless(ParticleProvider<T> inner) {
		return (o, l, x, y, z, vx, vy, vz) -> {
			Particle p = inner.createParticle(o, l, x, y, z, vx, vy, vz);
			if (p != null) ((TimeParticleAccess) p).maxi$timeless(true);
			return p;
		};
	}
}
