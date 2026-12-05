package com.maxi.paths.fate;

import com.maxi.fx.Sfx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.net.Net;
import com.maxi.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Every explosion of the Zuendung path (plan 2026-12-04-bomb-path, "BombBlast"). One helper for damage, knockback, sound, the
 * look (Net.BombFxS2C, client BombFxClient: flash, fireball, smoke, sparks, ground ring, light, shake) and the heat.
 * <ul>
 *   <li><b>Never</b> blocks (no level.explode, no fire blocks) and <b>never</b> the owner (nor the owner's minions or allies).</li>
 *   <li>Damage falls off with the distance to the nearest point of each body: 1 - d / r; the marked target takes at least
 *   fate_blast_min_falloff. Players take fate_pvp_damage_multiplier of it and fate_pvp_knockback_multiplier of the push.</li>
 *   <li>Sprengmeister (path power) scales damage and knockback.</li>
 *   <li>Heat: a blast that hit something gives fate_heat_hit, one that hit nothing fate_heat_miss (Fate.addHeat; Glut doubles).</li>
 *   <li>Grossbombe: when the owner is big-ready, the next skill blast (not a chain follower) becomes BIG: radius x1.8, damage x2,
 *   the emitter, a shock ring, bomb.big, a strong shake; then heat 0. A blast asked for as BIG also clears the heat.</li>
 *   <li>Glutnacht (fate_ember): every body hit burns fate_ember_fire_ticks.</li>
 * </ul>
 * Later tasks listen with {@link #listen} (the shrapnel mantle, the deeds of the hidden secrets: kills per blast, a boss).
 */
public final class BombBlast {
	private BombBlast() {}

	/** SMALL: bubbles, the jump, chain followers. NORMAL: a detonated mark. BIG: the Grossbombe. SILENT: no boom, no smoke. */
	public enum Kind { SMALL, NORMAL, BIG, SILENT;
		public static Kind byIndex(int i) { Kind[] v = values(); return i >= 0 && i < v.length ? v[i] : NORMAL; }
	}

	/** What a blast did: its final kind and radius, the bodies it hurt and the ones it killed. */
	public record Result(Kind kind, Vec3 at, float radius, List<LivingEntity> hit, List<LivingEntity> killed) {}

	/** Called after every blast that had an owner (deeds, Splittermantel). */
	@FunctionalInterface
	public interface Listener { void after(ServerPlayer owner, ServerLevel l, Result r); }

	private static final List<Listener> LISTENERS = new ArrayList<>();

	public static void listen(Listener l) { LISTENERS.add(l); }

	static double v(String k) { return Fate.v(k); }

	private static ServerPlayer BLASTING;

	/** The owner of the blast whose damage is being dealt right now, or null (Explosionsfest, FatePassives). */
	public static ServerPlayer blasting() { return BLASTING; }

	/** A blast of owner's at at. See the class comment. */
	public static Result explode(ServerPlayer owner, ServerLevel l, Vec3 at, float radius, float damage, Kind kind) {
		return explode(owner, l, at, radius, damage, kind, null, false);
	}

	/**
	 * marked: the body the bomb sat on (it takes at least the minimum falloff, also when its box is larger than the blast);
	 * follower: a chain follower (Kettenzuendung's pops), never turned into a Grossbombe.
	 */
	public static Result explode(ServerPlayer owner, ServerLevel l, Vec3 at, float radius, float damage, Kind kind, LivingEntity marked, boolean follower) {
		MagicData d = MagicState.get(owner);
		// the Grossbombe: the charge turns the next skill blast big; a blast asked for as BIG spends the heat as well
		if (kind != Kind.BIG && !follower && d.bigReady && Fate.consumeBig(owner)) kind = Kind.BIG;
		else if (kind == Kind.BIG) { d.bigReady = false; d.heat = 0; d.dirty = true; }
		// Stille Zuendung (hidden secret, BombSecrets): every blast but the Grossbombe goes off silent; a small one keeps its small push
		boolean small = kind == Kind.SMALL;
		if (kind != Kind.BIG && d.unlocked.contains("fate_silent")) kind = Kind.SILENT;
		if (kind == Kind.BIG) {
			radius *= (float) v("fate_big_radius_multiplier");
			damage *= (float) v("fate_big_damage_multiplier");
		}
		float pw = d.power(PathType.FATE); // Sprengmeister
		damage *= pw;
		if (kind == Kind.SILENT) damage *= (float) v("fate_silent_multiplier"); // Stille Zuendung
		double push = v("fate_blast_knockback") * pw * (kind == Kind.BIG ? 1.6 : small ? 0.6 : 1.0);
		double up = v("fate_blast_knockback_up") * (kind == Kind.BIG ? 1.5 : 1.0);
		boolean ember = d.unlocked.contains("fate_ember");

		List<LivingEntity> hit = new ArrayList<>(), killed = new ArrayList<>();
		final float r = radius;
		ServerPlayer outer = BLASTING;
		BLASTING = owner; // Explosionsfest (FatePassives.damageFactor) knows whose bomb is hurting
		try {
		List<LivingEntity> near = l.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r + 3),
				x -> x.isAlive() && !x.isSpectator() && SpellDamage.canHit(owner, x) && !SpellDamage.ally(owner, x));
		if (marked != null && marked.isAlive() && marked.level() == l && !near.contains(marked) && SpellDamage.canHit(owner, marked)) near.add(marked);
		for (LivingEntity x : near) {
			double dist = Math.sqrt(boxDistSqr(x.getBoundingBox(), at));
			double fall = 1 - dist / r;
			if (x == marked) fall = Math.max(fall, v("fate_blast_min_falloff"));
			if (fall <= 0) continue;
			boolean player = x instanceof Player;
			float dmg = (float) (damage * fall * (player ? v("fate_pvp_damage_multiplier") : 1));
			if (dmg > 0 && SpellDamage.hurt(x, owner, owner, PathType.FATE, dmg)) {
				hit.add(x);
				if (!x.isAlive()) killed.add(x);
				else if (ember) x.igniteForTicks(Math.max(x.getRemainingFireTicks(), (int) v("fate_ember_fire_ticks")));
			}
			if (x.isAlive()) {
				double f = push * fall * (player ? v("fate_pvp_knockback_multiplier") : 1);
				SpellDamage.knock(x, at, f, up * fall);
			}
		}
		} finally { BLASTING = outer; }

		// heat (the Grossbombe gives none: it just spent it), and the clock the heat decay waits on
		if (kind != Kind.BIG) Fate.addHeat(owner, (float) (hit.isEmpty() ? v("fate_heat_miss") : v("fate_heat_hit")));
		Fate.noteBlast(owner);

		sound(l, at, kind);
		Net.bombFx(l, at, kind.ordinal(), radius);
		if (kind == Kind.BIG) Net.shockwave(l, at, radius * 4, 0.8f);

		Result res = new Result(kind, at, radius, hit, killed);
		for (Listener li : LISTENERS) {
			try { li.after(owner, l, res); } catch (RuntimeException e) { com.maxi.Maxi.LOG.error("bomb listener failed", e); }
		}
		return res;
	}

	/** The boom: small pops high, a normal one deeper and louder, the Grossbombe deep with a rumble; silent only a soft pop. */
	private static void sound(ServerLevel l, Vec3 at, Kind kind) {
		switch (kind) {
			case SMALL -> Sfx.play(l, at, ModSounds.BOMB_SMALL, 1.6f, 1.05f);
			case NORMAL -> Sfx.play(l, at, ModSounds.BOMB_SMALL, 2.5f, 0.8f);
			case BIG -> Sfx.play(l, at, ModSounds.BOMB_BIG, 4.0f, 1.0f);
			case SILENT -> l.playSound(null, at.x, at.y, at.z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.PLAYERS, 0.8f, 0.6f);
		}
	}

	/** Squared distance from p to the nearest point of the box (0 inside it). */
	static double boxDistSqr(AABB b, Vec3 p) {
		double dx = Math.max(Math.max(b.minX - p.x, 0), p.x - b.maxX);
		double dy = Math.max(Math.max(b.minY - p.y, 0), p.y - b.maxY);
		double dz = Math.max(Math.max(b.minZ - p.z, 0), p.z - b.maxZ);
		return dx * dx + dy * dy + dz * dz;
	}
}
