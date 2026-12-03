package com.maxi.paths.mirror;

import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicServer;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.net.Net;
import com.maxi.paths.time.TimeControl;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Quecksilberblüte (mirror_bloom, plan 2026-12-03-mirror-bloom): the walker raises both arms, drops to a knee and drives both fists into the
 * ground; a disc of liquid chrome floods out over the floor and a forest of chrome spikes erupts in rings to the radius (the picture is the
 * client's: MirrorBloomClient, MirrorBloomRenderer; the timeline is MirrorBloomSpikes). Every foe the front passes is struck, thrown up and
 * hangs in the air as a chrome statue, then shatters; the bloom stands for a moment as a mirror and melts back into the walker.
 * <p>
 * This class is the rules and the sounds: the cast (one bloom per walker), the front that strikes, the statues (a foe is held with
 * TimeControl.freeze: a one-entity time zone, it simply does not tick, so nothing is left on it afterwards; the client draws it in chrome for
 * exactly that long, Net.MirrorChromeS2C with ticks) and the sound of every phase.
 */
final class MirrorBloom {
	private MirrorBloom() {}

	private static final class Statue {
		final int id;
		final long freezeAt, shatterAt;
		boolean frozen;
		Vec3 last;
		Statue(int id, long freezeAt, long shatterAt, Vec3 last) { this.id = id; this.freezeAt = freezeAt; this.shatterAt = shatterAt; this.last = last; }
	}

	private static final class Bloom {
		final UUID owner; final ServerLevel level; final Vec3 origin; final float radius, damage, power; final int statueTicks; final long start;
		final Set<Integer> struck = new HashSet<>();
		final List<Statue> statues = new ArrayList<>();
		long last = -1;
		boolean over;
		Bloom(UUID owner, ServerLevel level, Vec3 origin, float radius, float damage, float power, int statueTicks, long start) {
			this.owner = owner; this.level = level; this.origin = origin; this.radius = radius; this.damage = damage; this.power = power;
			this.statueTicks = statueTicks; this.start = start;
		}
	}

	private static final Map<UUID, Bloom> ACTIVE = new HashMap<>();
	private static boolean inited;

	static void init() {
		if (inited) return;
		inited = true;
		ServerTickEvents.END_SERVER_TICK.register(MirrorBloom::tick);
		// the foes still held are let go by TimeControl on a stop; nothing of the bloom itself is kept
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> ACTIVE.clear());
	}

	// ---------------------------------------------------------------- the cast

	static boolean cast(ServerPlayer p, MagicData d, float power) {
		if (ACTIVE.containsKey(p.getUUID())) return false;
		ServerLevel l = p.serverLevel();
		double fy = MirrorDouble.floorY(l, p.getX(), p.getY() + 0.6, p.getZ(), 5.0);
		if (Double.isNaN(fy)) { MagicServer.tell(p, "msg.maxi.mirrorpath.no_ground"); return false; }
		Vec3 origin = new Vec3(p.getX(), fy, p.getZ());
		float radius = Math.max(MirrorBloomSpikes.R_MIN + 1f, Mirror.v("mirror_bloom_radius"));
		int statue = Math.max(4, Mirror.ti("mirror_bloom_statue_ticks"));
		Bloom b = new Bloom(p.getUUID(), l, origin, radius, Mirror.v("mirror_bloom_damage"), power, statue, l.getGameTime());
		ACTIVE.put(p.getUUID(), b);

		// both arms run to chrome and stay so until the metal has come back (the arm pulse ends 6 ticks after the last bead)
		MirrorArm.both(p, MirrorBloomSpikes.END + 6);
		Net.MirrorBloomS2C m = new Net.MirrorBloomS2C(p.getId(), origin.x, origin.y, origin.z, p.getYRot(), l.random.nextLong(), l.getGameTime(), radius);
		for (ServerPlayer sp : PlayerLookup.around(l, origin, 96))
			if (ServerPlayNetworking.canSend(sp, Net.MirrorBloomS2C.TYPE)) ServerPlayNetworking.send(sp, m);
		// the first note of the hum that rises until the slam
		hum(l, origin, 0);
		return true;
	}

	// ---------------------------------------------------------------- the tick

	private static void tick(MinecraftServer server) {
		if (ACTIVE.isEmpty()) return;
		for (Iterator<Bloom> it = ACTIVE.values().iterator(); it.hasNext(); ) {
			Bloom b = it.next();
			ServerLevel l = b.level;
			long t = l.getGameTime() - b.start;
			ServerPlayer owner = server.getPlayerList().getPlayer(b.owner);
			boolean live = owner != null && owner.isAlive() && owner.level() == l && !owner.isSpectator();
			for (long k = b.last + 1; k <= t; k++) step(b, owner, live, k);
			b.last = Math.max(b.last, t);
			// without its walker the bloom strikes no more; the statues that are standing still shatter on their own clock
			if ((t > MirrorBloomSpikes.END || !live && t > MirrorBloomSpikes.SLAM) && b.statues.isEmpty()) it.remove();
		}
	}

	private static void step(Bloom b, ServerPlayer owner, boolean live, long k) {
		ServerLevel l = b.level;
		Vec3 o = b.origin;
		if (live) {
			if (k < MirrorBloomSpikes.SLAM) {
				if (k > 0 && k % 2 == 0) hum(l, o, k);
			} else if (k == MirrorBloomSpikes.SLAM) {
				slam(owner, b);
			}
			if (k >= MirrorBloomSpikes.SLAM && k <= MirrorBloomSpikes.HOLD_START) strike(owner, b, k, MirrorBloomSpikes.front(k, b.radius));
			// the forest chimes while it stands
			if (k >= MirrorBloomSpikes.HOLD_START && k < MirrorBloomSpikes.MELT_START && (k - MirrorBloomSpikes.HOLD_START) % 5 == 0) chime(l, b, k);
			// and runs while it melts, from the rim inward
			if (k >= MirrorBloomSpikes.MELT_START && k < MirrorBloomSpikes.END && (k - MirrorBloomSpikes.MELT_START) % 3 == 0) melt(l, b, k);
			if (k == MirrorBloomSpikes.END) absorb(owner, b);
		}
		if (k == MirrorBloomSpikes.END) b.over = true;
		statues(owner, b, k);
	}

	// ---------------------------------------------------------------- the phases

	/** The gather: a hum that climbs, two notes of the metal waking. */
	private static void hum(ServerLevel l, Vec3 o, long k) {
		float up = k / (float) MirrorBloomSpikes.SLAM;
		Vec3 at = o.add(0, 1.0, 0);
		Mirror.sound(l, at, SoundEvents.BEACON_POWER_SELECT, 0.5f, 0.6f + 0.8f * up);
		if (k == 0 || k == 6) Mirror.sound(l, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 0.7f + 0.9f * up);
	}

	/** The fists hit the floor: a flash, a shake, a crown of chrome at each fist and the stack of sounds. */
	private static void slam(ServerPlayer p, Bloom b) {
		ServerLevel l = b.level;
		Vec3 o = b.origin;
		Vec3 fwd = new Vec3(-Mth.sin(p.getYRot() * Mth.DEG_TO_RAD), 0, Mth.cos(p.getYRot() * Mth.DEG_TO_RAD));
		Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
		Vec3 fistR = o.add(fwd.scale(0.75)).add(right.scale(-0.3)), fistL = o.add(fwd.scale(0.75)).add(right.scale(0.3));
		Fx.flash(l, o.add(0, 0.5, 0), 0xDFF8FF, 9f);
		Net.shake(l, o, 24, 0.6f, 10);
		MirrorFx.crownModel(l, fistR, 2.0f);
		MirrorFx.crownModel(l, fistL, 2.0f);
		MirrorFx.crown(l, o, 1.6, 14);
		Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 5f, 12, 0), fistR, 1, 0, 0);
		Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 5f, 12, 0), fistL, 1, 0, 0);
		Fx.ring(l, o.add(0, 0.12, 0), 1.1, 0xBFEFFF, 30, 0.34f, 0.34);
		Fx.send(l, ParticleTypes.END_ROD, o.add(0, 0.4, 0), 10, 0.9, 0.12);
		Mirror.sound(l, o, SoundEvents.ANVIL_LAND, 1.0f, 0.5f);
		Mirror.sound(l, o, SoundEvents.TRIDENT_THUNDER.value(), 0.7f, 1.5f);
		Mirror.sound(l, o, SoundEvents.GENERIC_EXPLODE.value(), 0.4f, 1.6f);
		for (int i = 0; i < 3; i++) Mirror.sound(l, o.add(l.random.nextGaussian() * 0.8, 0.2, l.random.nextGaussian() * 0.8), SoundEvents.AMETHYST_CLUSTER_BREAK, 0.9f, 1.0f + 0.35f * i + l.random.nextFloat() * 0.2f);
		MirrorFx.form(l, o, 1.1f);
	}

	/** The still forest: bells here and there, every few ticks a different pitch. */
	private static void chime(ServerLevel l, Bloom b, long k) {
		var r = l.random;
		for (int i = 0; i < 2; i++) {
			double a = r.nextDouble() * Mth.TWO_PI, rr = 2.0 + r.nextDouble() * (b.radius - 2.0);
			Vec3 at = b.origin.add(Math.cos(a) * rr, 2.0, Math.sin(a) * rr);
			Mirror.sound(l, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.55f, 1.1f + r.nextFloat() * 0.7f);
		}
		if ((k - MirrorBloomSpikes.HOLD_START) % 10 == 0) Mirror.sound(l, b.origin.add(0, 1, 0), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5f, 1.2f);
	}

	/** The melt: wet sounds on the ring that is sagging now. */
	private static void melt(ServerLevel l, Bloom b, long k) {
		var r = l.random;
		float m = (k - MirrorBloomSpikes.MELT_START) / (float) MirrorBloomSpikes.SPREAD;
		double rim = Mth.lerp(Mth.clamp(m, 0f, 1f), b.radius, MirrorBloomSpikes.R_MIN);
		for (int i = 0; i < 2; i++) {
			double a = r.nextDouble() * Mth.TWO_PI;
			Vec3 at = b.origin.add(Math.cos(a) * rim, 0.5, Math.sin(a) * rim);
			Mirror.sound(l, at, SoundEvents.HONEY_BLOCK_SLIDE, 0.6f, 1.1f + r.nextFloat() * 0.3f);
			if (i == 0) Mirror.sound(l, at, SoundEvents.BUCKET_EMPTY_LAVA, 0.3f, 1.7f);
		}
	}

	/** The last bead is drawn into the hands, with a chime. */
	private static void absorb(ServerPlayer p, Bloom b) {
		ServerLevel l = b.level;
		Mirror.sound(l, p.position().add(0, 1, 0), SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.8f);
		Mirror.sound(l, p.position().add(0, 1, 0), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5f, 1.9f);
		for (HumanoidArm arm : HumanoidArm.values())
			Fx.send(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.9f, 14, 0.2f), Mirror.hand(p, arm), 5, 0.22, 0.05);
		Fx.send(l, ParticleTypes.END_ROD, p.position().add(0, 1.0, 0), 4, 0.35, 0.03);
	}

	// ---------------------------------------------------------------- the front strikes

	/** Every living thing the front has passed and not yet struck: damage, thrown up, turned to a statue (a player is only struck). */
	private static void strike(ServerPlayer owner, Bloom b, long k, float front) {
		ServerLevel l = b.level;
		Vec3 o = b.origin;
		AABB box = new AABB(o.x - front - 1.5, o.y - 3.0, o.z - front - 1.5, o.x + front + 1.5, o.y + 6.0, o.z + front + 1.5);
		for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, box, x -> x != owner && x.isAlive() && !b.struck.contains(x.getId()))) {
			double dx = e.getX() - o.x, dz = e.getZ() - o.z, d = Math.sqrt(dx * dx + dz * dz);
			if (d - e.getBbWidth() * 0.5 > front) continue;
			if (!SpellDamage.canHit(owner, e)) continue;
			b.struck.add(e.getId());
			hit(owner, b, e, dx, dz, d, k);
		}
	}

	private static void hit(ServerPlayer owner, Bloom b, LivingEntity e, double dx, double dz, double d, long k) {
		ServerLevel l = b.level;
		float dmg = b.damage * b.power * (e instanceof Player ? MirrorDoubles.pvpFactor() : 1f);
		SpellDamage.hurt(e, owner, owner, PathType.MIRROR, dmg);
		// thrown up and a little outward; the heavy are barely lifted
		Vec3 out = d > 0.05 ? new Vec3(dx / d, 0, dz / d) : new Vec3(1, 0, 0).yRot(l.random.nextFloat() * Mth.TWO_PI);
		double res = Math.max(0.15, 1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
		e.setDeltaMovement(out.x * 0.22 * res, 0.85 * res, out.z * 0.22 * res);
		e.hurtMarked = true;
		e.fallDistance = 0f;
		Vec3 feet = e.position().add(0, 0.2, 0);
		Vec3 body = e.position().add(0, e.getBbHeight() * 0.5, 0);
		MirrorFx.splash(l, feet, out.add(0, 1.2, 0).normalize(), 10);
		MirrorFx.splashSound(l, body, 0.8f);
		Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 3f, 10, 0), feet, 1, 0, 0);
		if (e instanceof Player) return;
		if (!e.isAlive()) { shatterFx(l, body); return; }
		// the statue: chrome at once on every client that sees it, held a few ticks later when it has risen
		long freezeAt = k + MirrorBloomSpikes.FREEZE_DELAY;
		b.statues.add(new Statue(e.getId(), freezeAt, freezeAt + b.statueTicks, body));
		mark(l, e.position(), new int[] {e.getId()}, MirrorBloomSpikes.FREEZE_DELAY + b.statueTicks + 1);
	}

	/** Tells everyone near to draw (ticks above 0) or stop drawing (ticks below 0) these entities in chrome. */
	private static void mark(ServerLevel l, Vec3 at, int[] ids, int ticks) {
		Net.MirrorChromeS2C m = new Net.MirrorChromeS2C(ids, ticks);
		for (ServerPlayer sp : PlayerLookup.around(l, at, 160))
			if (ServerPlayNetworking.canSend(sp, Net.MirrorChromeS2C.TYPE)) ServerPlayNetworking.send(sp, m);
	}

	// ---------------------------------------------------------------- the statues

	private static void statues(ServerPlayer owner, Bloom b, long k) {
		if (b.statues.isEmpty()) return;
		ServerLevel l = b.level;
		for (Iterator<Statue> it = b.statues.iterator(); it.hasNext(); ) {
			Statue s = it.next();
			Entity ent = l.getEntity(s.id);
			if (!(ent instanceof LivingEntity e) || e.isRemoved() || !e.isAlive()) {
				// killed or gone while it hung there: it shatters where it was seen last
				shatterFx(l, s.last);
				mark(l, s.last, new int[] {s.id}, -1);
				it.remove();
				continue;
			}
			s.last = e.position().add(0, e.getBbHeight() * 0.5, 0);
			if (!s.frozen && k >= s.freezeAt) {
				s.frozen = true;
				// held in the air: a one-entity time zone (it gets no tick, so it hangs where it is; hits are stored and land when it ends)
				TimeControl.freeze(e, b.statueTicks, false, owner);
				MirrorFx.harden(l, s.last, 1.1f);
				Mirror.chromeBurst(l, s.last, 6, 0.3);
				Fx.send(l, ParticleTypes.END_ROD, s.last, 3, e.getBbWidth() * 0.5, 0.02);
			}
			if (k >= s.shatterAt) {
				shatterFx(l, s.last);
				mark(l, s.last, new int[] {s.id}, -1);
				it.remove();
			}
		}
	}

	/** The statue bursts into mercury: beads, a crown and the sound of breaking glass-metal. */
	private static void shatterFx(ServerLevel l, Vec3 at) {
		Mirror.chromeBurst(l, at, 24, 0.45);
		Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 4f, 12, 0), at, 1, 0, 0);
		Mirror.sound(l, at, SoundEvents.AMETHYST_BLOCK_BREAK, 1.1f, 1.4f);
		Mirror.sound(l, at, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.7f, 1.8f);
		MirrorFx.splashSound(l, at, 0.6f);
	}
}
