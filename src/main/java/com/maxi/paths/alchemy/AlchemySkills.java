package com.maxi.paths.alchemy;

import com.maxi.Config;
import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.*;

import static com.maxi.paths.alchemy.Alchemy.sound;
import static com.maxi.paths.alchemy.Alchemy.ti;
import static com.maxi.paths.alchemy.Alchemy.v;

/**
 * The Alchemist's spells. Everything is decided here on the server; clients draw VialEntity and AlchemyFxEntity (Blockbench
 * models) and the player rig clips alchemy_* named after the skills.
 *   alchemy_vial        Vial: throws the current element, which then moves on (acid, flame, frost, volatile)
 *   alchemy_transmute   Transmutation: a mob becomes a sheep for a while; players and bosses turn to stone
 *   alchemy_cauldron    Witch's Cauldron: lobs vials of every element at the nearest foe
 *   alchemy_elixir      Elixir: drink the current element for a while (acid melee, flame aura, frost shell)
 *   alchemy_catalyst    Catalyst: a big flask that sets every mark in its blast reacting
 *   alchemy_stone       Philosopher's Stone (mastery): vial fans, double reactions, wider transmutation, gold from kills
 *   alchemy_homunculus  Homunculus (secret): a flask-creature at your side throwing vials at the nearest foe
 *   alchemy_acidrain    Acid Rain (secret): a cloud that rains acid and marks everything below
 */
public final class AlchemySkills {
	private AlchemySkills() {}

	public static void register() {
		Skills.skill("alchemy_vial", 6, 10, Pose.PUSH, 8, AlchemySkills::vial);
		Skills.skill("alchemy_transmute", 30, 400, Pose.PUSH, 14, AlchemySkills::transmute);
		Skills.skill("alchemy_cauldron", 35, 400, Pose.SLAM, 16, AlchemySkills::cauldron);
		Skills.skill("alchemy_elixir", 20, 300, Pose.SELF, 16, AlchemySkills::elixir);
		Skills.skill("alchemy_catalyst", 40, 360, Pose.THRUST, 14, AlchemySkills::catalyst);
		Skills.skill("alchemy_stone", 80, 2400, Pose.RAISE, 40, AlchemySkills::stone);
		Skills.skill("alchemy_homunculus", 40, 1200, Pose.SELF, 14, AlchemySkills::homunculus);
		Skills.skill("alchemy_acidrain", 40, 900, Pose.RAISE, 16, AlchemySkills::acidRain);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			HOMUNCULI.clear();
			Alchemy.shutdown(server);
		});
	}

	/** Roughly where the throwing hand is (right hand, a little ahead). */
	static Vec3 hand(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		return p.getEyePosition().add(look.scale(0.6)).subtract(0, 0.35, 0).add(new Vec3(-look.z, 0, look.x).normalize().scale(0.35));
	}

	/** The elements this player's vials cycle through: three, four with the volatile passive. */
	static int elements(MagicData d) { return d.unlocked.contains("alchemy_p_volatile") ? 4 : 3; }

	static int randomElement(ServerLevel l, MagicData d) { return l.random.nextInt(elements(d)); }

	// ---------------------------------------------------------------- vial

	/** A vial thrown from the hand along the look, yawOff degrees to the side. */
	static VialEntity throwVial(ServerPlayer p, int element, boolean big, float speed, float yawOff) {
		ServerLevel l = p.serverLevel();
		VialEntity vial = new VialEntity(l, p);
		vial.setElement(element);
		vial.setBig(big);
		vial.setPos(hand(p));
		vial.shootFromRotation(p, p.getXRot() - 2f, p.getYRot() + yawOff, 0f, speed, 0f);
		l.addFreshEntity(vial);
		return vial;
	}

	static boolean vial(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int max = elements(d);
		if (d.element < 0 || d.element >= max) d.element = 0;
		int n = Alchemy.stone(p) ? Math.max(1, (int) Config.dmg("alchemy_stone_fan")) : 1;
		for (int i = 0; i < n; i++) throwVial(p, d.element, false, v("alchemy_vial_speed"), (i - (n - 1) / 2f) * 12f);
		sound(l, p.position(), SoundEvents.SPLASH_POTION_THROW, 0.8f, 1.1f + d.element * 0.05f);
		sound(l, p.position(), SoundEvents.BOTTLE_FILL, 0.5f, 1.4f);
		Fx.send(l, Alchemy.liquid(d.element), hand(p), 3, 0.1, 0.03);
		d.element = (d.element + 1) % max;
		d.dirty = true;
		return true;
	}

	// ---------------------------------------------------------------- transmutation

	static boolean transmute(ServerPlayer p, MagicData d, float power) {
		LivingEntity t = Targeting.lookEntity(p, v("alchemy_transmute_range"));
		if (t == null || SpellDamage.ally(p, t)) { MagicServer.tell(p, "msg.maxi.alchemy.no_target"); return false; }
		List<LivingEntity> all = new ArrayList<>();
		all.add(t);
		if (Alchemy.stone(p)) for (LivingEntity o : Alchemy.foes(p, t.position(), v("alchemy_stone_area_radius"))) if (o != t) all.add(o);
		int done = 0;
		for (LivingEntity o : all) if (Alchemy.transmute(p, o)) done++;
		if (done == 0) { MagicServer.tell(p, "msg.maxi.alchemy.no_target"); return false; }
		Alchemy.sound(p.serverLevel(), p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 0.7f);
		return true;
	}

	// ---------------------------------------------------------------- cauldron

	/**
	 * A vial lobbed in an arc from a point to a creature, landing in about T ticks: the flight is solved for the vial's own
	 * motion (each tick: move, drag 0.99, gravity 0.05), the aim leads a moving foe a little.
	 */
	static void lob(ServerLevel l, ServerPlayer owner, Vec3 from, LivingEntity target, int element, int T) {
		Vec3 vel = target.getDeltaMovement();
		Vec3 to = Alchemy.mid(target).add(vel.x * T * 0.6, 0, vel.z * T * 0.6);
		double s = (1 - Math.pow(0.99, T)) / 0.01;
		double dx = to.x - from.x, dy = to.y - from.y, dz = to.z - from.z;
		VialEntity vial = new VialEntity(l, owner);
		vial.setElement(element);
		vial.setPos(from);
		vial.setDeltaMovement(dx / s, (dy + 5 * T) / s - 5, dz / s);
		l.addFreshEntity(vial);
		sound(l, from, SoundEvents.SPLASH_POTION_THROW, 0.7f, 0.9f + l.random.nextFloat() * 0.3f);
	}

	static boolean cauldron(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 c = Alchemy.ground(l, Targeting.lookPoint(p, v("alchemy_cauldron_range")));
		int life = ti("alchemy_cauldron_ticks"), every = Math.max(1, ti("alchemy_cauldron_interval_ticks"));
		float reach = v("alchemy_cauldron_reach");
		AlchemyFxEntity fx = AlchemyFxEntity.spawn(l, AlchemyFxEntity.CAULDRON, c, life + 20, 1f, -1);
		Fx.send(l, ParticleTypes.WITCH, c.add(0, 1, 0), 10, 0.4, 0.05);
		Fx.send(l, ParticleTypes.BUBBLE_POP, c.add(0, 0.9, 0), 6, 0.3, 0.03);
		sound(l, c, SoundEvents.BREWING_STAND_BREW, 1.2f, 0.6f);
		sound(l, c, SoundEvents.WITCH_CELEBRATE, 0.8f, 0.9f);
		sound(l, c, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 0.8f, 0.8f);
		int n = Math.max(1, life / every);
		Scheduler.repeat(10, every, n, i -> {
			boolean last = i >= n - 1;
			if (p.isRemoved() || !p.isAlive() || !fx.isAlive()) { if (fx.isAlive()) fx.collapse(10); return false; }
			Vec3 pot = c.add(0, 1.1, 0);
			LivingEntity foe = null;
			double best = Double.MAX_VALUE;
			for (LivingEntity e : Alchemy.foes(p, c, reach)) {
				double dd = e.distanceToSqr(c);
				if (dd < best) { best = dd; foe = e; }
			}
			if (foe != null) lob(l, p, pot, foe, randomElement(l, d), 26);
			Fx.send(l, ParticleTypes.BUBBLE_POP, pot.add(0, 0.2, 0), 4, 0.3, 0.03);
			Fx.send(l, Alchemy.liquid(randomElement(l, d)), pot, 3, 0.3, 0.05);
			sound(l, c, i % 2 == 0 ? SoundEvents.BUBBLE_COLUMN_BUBBLE_POP : SoundEvents.LAVA_POP, 0.6f, 0.8f + l.random.nextFloat() * 0.4f);
			if (last) fx.collapse(10);
			return true;
		});
		return true;
	}

	// ---------------------------------------------------------------- elixir

	static boolean elixir(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int element = Alchemy.el(d.element);
		int ticks = ti(d.unlocked.contains("alchemy_p_splash") ? "alchemy_elixir_ticks_upgraded" : "alchemy_elixir_ticks");
		Alchemy.startElixir(p, element, ticks);
		sound(l, p.position(), SoundEvents.GENERIC_DRINK, 1f, 1f);
		Scheduler.after(8, () -> {
			if (!p.isAlive()) return;
			sound(l, p.position(), SoundEvents.WITCH_DRINK, 0.6f, 1.2f);
			Fx.burst(l, p.position().add(0, 1.2, 0), Alchemy.COLOR[element], 8, 0.15, 0.25f);
			sound(l, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 0.9f + element * 0.2f);
		});
		Fx.send(l, Alchemy.liquid(element), p.position().add(0, 1.4, 0), 8, 0.3, 0.05);
		return true;
	}

	// ---------------------------------------------------------------- catalyst

	static boolean catalyst(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		throwVial(p, Alchemy.el(d.element), true, v("alchemy_catalyst_speed"), 0f);
		sound(l, p.position(), SoundEvents.SPLASH_POTION_THROW, 1f, 0.6f);
		sound(l, p.position(), SoundEvents.WITCH_THROW, 0.8f, 0.7f);
		Fx.send(l, Alchemy.liquid(d.element), hand(p), 5, 0.12, 0.04);
		return true;
	}

	// ---------------------------------------------------------------- Philosopher's Stone

	static boolean stone(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		int ticks = ti("alchemy_stone_ticks");
		AlchemyFxEntity st = AlchemyFxEntity.spawn(l, AlchemyFxEntity.STONE, p.position(), ticks + 20, 1f, p.getId(), 2.3f, 0f, 0f, Vec3.ZERO);
		AlchemyFxEntity ci = AlchemyFxEntity.spawn(l, AlchemyFxEntity.CIRCLE, p.position(), ticks + 20, 2.2f, p.getId(), 0f, 0f, 0f, Vec3.ZERO);
		Alchemy.startStone(p, ticks, st, ci);
		Vec3 c = p.position().add(0, 1, 0);
		for (int i = 0; i < 4; i++) Fx.ring(l, c.add(0, i * 0.4 - 0.6, 0), 1.3, Alchemy.COLOR[i], 14, 0.25f, 0.06);
		Fx.flash(l, c, 0xFFD060, 3.5f);
		sound(l, p.position(), SoundEvents.BEACON_ACTIVATE, 1.4f, 0.7f);
		sound(l, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.5f, 0.6f);
		sound(l, p.position(), SoundEvents.BREWING_STAND_BREW, 1.2f, 0.5f);
		return true;
	}

	// ---------------------------------------------------------------- homunculus (secret)

	private static final Map<UUID, AlchemyFxEntity> HOMUNCULI = new HashMap<>();

	static boolean homunculus(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		UUID id = p.getUUID();
		AlchemyFxEntity old = HOMUNCULI.remove(id);
		if (old != null && old.isAlive()) old.fadeOut();
		int life = ti("alchemy_homunculus_ticks"), every = Math.max(1, ti("alchemy_homunculus_interval_ticks"));
		AlchemyFxEntity fx = AlchemyFxEntity.spawn(l, AlchemyFxEntity.HOMUNCULUS, p.position(), life + 20, 1f, p.getId(), 0f, p.getYRot(), 0f, Vec3.ZERO);
		HOMUNCULI.put(id, fx);
		Fx.send(l, ParticleTypes.WITCH, p.position().add(0, 1, 0), 10, 0.4, 0.05);
		sound(l, p.position(), SoundEvents.BREWING_STAND_BREW, 1f, 1.2f);
		sound(l, p.position(), SoundEvents.WITCH_CELEBRATE, 0.9f, 1.3f);
		sound(l, p.position(), SoundEvents.GLASS_BREAK, 0.5f, 1.6f);
		int n = Math.max(1, life / every);
		Scheduler.repeat(every, every, n, i -> {
			boolean gone = HOMUNCULI.get(id) != fx || !fx.isAlive() || p.isRemoved() || !p.isAlive();
			if (gone || i >= n - 1) {
				if (HOMUNCULI.get(id) == fx) HOMUNCULI.remove(id);
				if (fx.isAlive()) fx.fadeOut();
				if (gone) return false;
			}
			// it stands at your right side, a little above the ground
			Vec3 look = Targeting.flat(p.getLookAngle());
			Vec3 from = p.position().add(new Vec3(-look.z, 0, look.x).scale(0.8)).add(0, 1.0, 0);
			LivingEntity foe = null;
			double best = Double.MAX_VALUE;
			for (LivingEntity e : Alchemy.foes(p, from, 12)) {
				double dd = e.distanceToSqr(from);
				if (dd < best) { best = dd; foe = e; }
			}
			if (foe == null) return true;
			int T = Math.max(12, Math.min(30, (int) (8 + Math.sqrt(best) * 1.5)));
			lob(l, p, from, foe, randomElement(l, d), T);
			Fx.send(l, ParticleTypes.WITCH, from, 3, 0.15, 0.03);
			return true;
		});
		return true;
	}

	// ---------------------------------------------------------------- acid rain (secret)

	private static final DustParticleOptions ACID_DROP = new DustParticleOptions(new Vector3f(0.55f, 0.88f, 0.23f), 1.0f);

	static boolean acidRain(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 c = Alchemy.ground(l, Targeting.lookPoint(p, v("alchemy_acidrain_range")));
		float r = v("alchemy_acidrain_radius");
		int life = ti("alchemy_acidrain_ticks");
		Vec3 top = c.add(0, 4.5, 0);
		AlchemyFxEntity cloud = AlchemyFxEntity.spawn(l, AlchemyFxEntity.CLOUD, top, life + 20, r, -1);
		cloud.setElement(Alchemy.ACID);
		sound(l, c, SoundEvents.BREWING_STAND_BREW, 1.2f, 0.5f);
		sound(l, c, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 1f, 0.5f);
		sound(l, top, SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.5f);
		int n = Math.max(1, life / 10);
		Scheduler.repeat(5, 10, n, i -> {
			boolean last = i >= n - 1;
			if (p.isRemoved() || !p.isAlive() || !cloud.isAlive()) { if (cloud.isAlive()) cloud.fadeOut(); return false; }
			for (int k = 0; k < 5; k++) {
				double a = l.random.nextDouble() * Math.PI * 2, rr = Math.sqrt(l.random.nextDouble()) * r * 0.9;
				Vec3 at = top.add(Math.cos(a) * rr, -0.4, Math.sin(a) * rr);
				Fx.send(l, k % 2 == 0 ? ParticleTypes.FALLING_SPORE_BLOSSOM : ACID_DROP, at, 1, 0.05, 0);
			}
			Fx.send(l, Fx.opt(ModParticles.GLOW, Alchemy.COLOR[Alchemy.ACID], 0.2f, 14, 0.02f), top.add(0, -0.4, 0), 2, r * 0.5, 0);
			if (i % 2 == 0) {
				for (LivingEntity e : Alchemy.foes(p, c.add(0, 1, 0), r)) {
					Alchemy.hurt(p, e, null, v("alchemy_acidrain_tick"));
					if (e.isAlive()) Alchemy.apply(p, e, Alchemy.ACID);
				}
				sound(l, c, SoundEvents.LAVA_POP, 0.35f, 1.4f + l.random.nextFloat() * 0.3f);
				sound(l, c, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.5f, 0.8f);
			}
			if (last) cloud.fadeOut();
			return true;
		});
		return true;
	}

	/** Server stop: per-player and per-entity state keyed by game time or entity id must not leak into the next world. */
	public static void clearState() { HOMUNCULI.clear(); }
}
