package com.maxi.paths.nature;

import com.maxi.Config;
import com.maxi.magic.*;
import com.maxi.net.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Nature: the druid. A living staff that shoots seeds, five spells (root grip, tree of life, thorn wall,
 * blossom blessing, earth giant), the mastery Grove of the Ancients, and two secret scrolls (rebirth,
 * eternal spring). A strong healer. Visuals: GroveEntity (Blockbench models) + NatureFx events.
 */
public final class Druid {
	private Druid() {}

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }

	public static void register() {
		Skills.skill("nature_root_grip", 15, 120, Pose.PUSH, 12, Druid::rootGrip);
		Skills.skill("nature_lifetree", 30, 400, Pose.RAISE, 16, Druid::lifeTree);
		Skills.skill("nature_thornwall", 20, 240, Pose.SLAM, 14, Druid::thornWall);
		Skills.skill("nature_blossom", 30, 300, Pose.SELF, 14, Druid::blossom);
		Skills.skill("nature_giant", 35, 260, Pose.SLAM, 18, Druid::giant);
		Skills.skill("nature_grove", 80, 2400, Pose.RAISE, 30, Druid::grove);
		Skills.skill("nature_rebirth", 30, 900, Pose.SELF, 14, Druid::rebirth);
		Skills.skill("nature_spring", 30, 600, Pose.RAISE, 16, Druid::spring);
	}

	static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
		com.maxi.fx.Sfx.play(l, at, s, vol, pitch);
	}

	static boolean undead(LivingEntity e) { return e.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD); }
	static boolean friend(ServerPlayer p, LivingEntity e) { return e == p || SpellDamage.ally(p, e); }

	/** When each creature last showed the big heal burst (petals, motes, flash), by game time. */
	private static final Map<UUID, Long> HEAL_SHOWN = new HashMap<>();

	/** Every druid heal goes through here: the passive makes it stronger. The heal always shows, but the big burst at most
	 * every 3 s per creature (heals over time, blossom, grove and tree tick every second); in between a few quiet motes. */
	static void heal(ServerPlayer p, LivingEntity e, float amount) {
		if (MagicState.get(p).unlocked.contains("nature_p_heal")) amount *= v("nature_heal_multiplier");
		if (e.getHealth() < e.getMaxHealth()) e.heal(amount);
		ServerLevel l = p.serverLevel();
		Vec3 at = e.position().add(0, e.getBbHeight() * 0.5, 0);
		long now = l.getGameTime();
		Long last = HEAL_SHOWN.get(e.getUUID());
		if (last == null || now - last >= 60) { HEAL_SHOWN.put(e.getUUID(), now); NatureFx.heal(l, at, 0.6f); }
		else pollen(l, at, 2);
	}

	/** A few slow pollen motes drifting up: the quiet sign of life (seed glimmer, heals between bursts). */
	static void pollen(ServerLevel l, Vec3 at, int n) {
		for (int i = 0; i < n; i++)
			com.maxi.fx.Fx.moving(l, com.maxi.fx.Fx.opt(com.maxi.registry.ModParticles.LIFE_POLLEN, 0xFFFFFF, 0.5f, 30, -0.02f),
					at.add((l.random.nextDouble() - 0.5) * 0.8, (l.random.nextDouble() - 0.5) * 0.8, (l.random.nextDouble() - 0.5) * 0.8), new Vec3(0, 0.02, 0));
	}

	static Vec3 ground(ServerLevel l, Vec3 at) {
		BlockPos g = Targeting.ground(l, at.x, at.y + 1, at.z);
		return g == null ? at : new Vec3(at.x, g.getY() + 1.0, at.z);
	}

	static List<LivingEntity> foes(ServerPlayer p, Vec3 c, double r) {
		List<LivingEntity> out = new ArrayList<>(Targeting.around(p, c, r));
		out.removeIf(e -> friend(p, e));
		return out;
	}

	// ---------------------------------------------------------------- staff

	private static final Map<UUID, Long> SHOT_READY = new HashMap<>();

	/** Left click with the staff: a glowing seed that bursts into thorns on a foe and heals an ally it passes. */
	public static void shoot(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.NATURE) || !p.getMainHandItem().isEmpty() || p.isSpectator()) return;
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		if (SHOT_READY.getOrDefault(p.getUUID(), 0L) > now) return;
		SHOT_READY.put(p.getUUID(), now + (long) Config.dmg("nature_m1_cooldown_ticks"));
		Net.pose(p, Pose.THRUST.ordinal(), 8, "nature_m1");
		Vec3 look = p.getLookAngle();
		float yaw = p.yBodyRot * ((float) Math.PI / 180f);
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		Vec3 from = p.getEyePosition().add(look.scale(0.9)).add(right.scale(0.35)).subtract(0, 0.2, 0);
		seed(l, p, from, look.scale(v("nature_seed_speed")), d.power(PathType.NATURE), false);
		sound(l, p.position(), SoundEvents.AZALEA_LEAVES_BREAK, 1f, 1.4f);
		sound(l, p.position(), SoundEvents.ALLAY_THROW, 0.8f, 1.3f);
	}

	static void seed(ServerLevel l, ServerPlayer p, Vec3 from, Vec3 vel, float power, boolean child) {
		GroveEntity s = GroveEntity.spawn(l, GroveEntity.SEED, p, from, 0.7f, 30);
		s.velocity = vel;
		s.power = power;
		s.part = child;
	}

	static void seedHit(ServerLevel l, GroveEntity s, ServerPlayer p, LivingEntity v) {
		SpellDamage.hurt(v, s, p, PathType.NATURE, v("nature_seed") * s.power);
		v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1));
		GroveEntity.spawn(l, GroveEntity.THORNS, p, v.position(), Math.max(0.8f, v.getBbWidth() * 1.4f), 30);
		NatureFx.burst(l, v.position().add(0, v.getBbHeight() * 0.5, 0), 0.6f);
		sound(l, v.position(), SoundEvents.SWEET_BERRY_BUSH_BREAK, 1f, 0.9f);
		if (!s.part && MagicState.get(p).unlocked.contains("nature_p_seeds")) {
			// the seed splits and leaps on to the two nearest other foes
			List<LivingEntity> near = foes(p, v.position(), 7);
			near.remove(v);
			near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(v)));
			for (int i = 0; i < Math.min(2, near.size()); i++) {
				Vec3 from = v.position().add(0, v.getBbHeight() * 0.7, 0), to = near.get(i).position().add(0, near.get(i).getBbHeight() * 0.5, 0);
				seed(l, p, from, to.subtract(from).normalize().scale(1.2), s.power * 0.7f, true);
			}
		}
	}

	// ---------------------------------------------------------------- spells

	/** Root grip: roots burst up under every foe round the spot you look at and hold them fast. */
	static boolean rootGrip(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 c = ground(l, Targeting.lookPoint(p, v("nature_roots_range")));
		int life = d.unlocked.contains("nature_p_roots") ? ti("nature_roots_ticks_upgraded") : ti("nature_roots_ticks");
		List<LivingEntity> fs = foes(p, c, v("nature_roots_radius"));
		for (LivingEntity f : fs) {
			GroveEntity r = GroveEntity.spawn(l, GroveEntity.ROOTS, p, ground(l, f.position()), Math.max(1.2f, f.getBbWidth() * 2f), life);
			r.setTarget(f);
			r.power = power;
			NatureFx.burst(l, f.position(), 0.8f);
		}
		if (fs.isEmpty()) { GroveEntity.spawn(l, GroveEntity.ROOTS, p, c, 1.4f, 30); NatureFx.burst(l, c, 0.8f); }
		Net.shake(l, c, 16, 0.2f, 6);
		sound(l, c, SoundEvents.ROOTED_DIRT_BREAK, 1.5f, 0.6f);
		sound(l, c, SoundEvents.HANGING_ROOTS_BREAK, 1.5f, 0.8f);
		return true;
	}

	/** Tree of life: a tree grows in seconds, heals allies near it and drops healing fruit. */
	static boolean lifeTree(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 at = Targeting.lookPoint(p, v("nature_tree_range"));
		if (at.distanceTo(p.position()) < 3) at = p.position().add(Targeting.flat(p.getLookAngle()).scale(3));
		at = ground(l, at);
		GroveEntity t = GroveEntity.spawn(l, GroveEntity.TREE, p, at, 1.2f, ti("nature_tree_ticks"));
		t.power = power;
		NatureFx.burst(l, at, 1.2f);
		sound(l, at, SoundEvents.ROOTED_DIRT_PLACE, 1.5f, 0.7f);
		sound(l, at, SoundEvents.AZALEA_PLACE, 1.5f, 0.6f);
		Vec3 crown = at.add(0, 4, 0);
		Scheduler.after(15, () -> sound(l, crown, SoundEvents.AZALEA_LEAVES_PLACE, 2f, 0.6f));
		return true;
	}

	/** Thorn wall: a wall of thorny vines across your path; whoever pushes through it is torn and thrown back. */
	static boolean thornWall(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 at = ground(l, p.position().add(Targeting.flat(p.getLookAngle()).scale(3.5)));
		GroveEntity w = GroveEntity.spawn(l, GroveEntity.WALL, p, at, 1f, ti("nature_wall_ticks"));
		w.power = power;
		for (int i = -3; i <= 3; i++) NatureFx.burst(l, at.add(Targeting.flat(new Vec3(-p.getLookAngle().z, 0, p.getLookAngle().x)).scale(i)), 0.6f);
		sound(l, at, SoundEvents.SWEET_BERRY_BUSH_PLACE, 2f, 0.6f);
		sound(l, at, SoundEvents.ROOTED_DIRT_BREAK, 1.5f, 0.7f);
		return true;
	}

	/** Blossom blessing: a whirl of petals heals you and every ally near you and washes away poisons. */
	static boolean blossom(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		GroveEntity b = GroveEntity.spawn(l, GroveEntity.BLOSSOM, p, p.position(), 1f, 60);
		b.follow = true;
		for (Player pl : l.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(v("nature_blossom_radius")))) {
			if (!friend(p, pl)) continue;
			heal(p, pl, v("nature_blossom_heal") * power);
			for (var bad : List.of(MobEffects.POISON, MobEffects.WITHER, MobEffects.HUNGER, MobEffects.MOVEMENT_SLOWDOWN, MobEffects.WEAKNESS, MobEffects.BLINDNESS))
				pl.removeEffect(bad);
			pl.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
		}
		sound(l, p.position(), SoundEvents.CHERRY_LEAVES_PLACE, 2f, 0.8f);
		sound(l, p.position(), com.maxi.registry.ModSounds.LIFE_BLOOM, 1.5f, 1f);
		return true;
	}

	/** Earth giant: an arm of braided roots rises and slams its fist down on the spot you look at. */
	static boolean giant(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 at = ground(l, Targeting.lookPoint(p, v("nature_giant_range")));
		GroveEntity g = GroveEntity.spawn(l, GroveEntity.GIANT, p, at, 1f, 50);
		g.power = power;
		NatureFx.burst(l, at, 1.4f);
		sound(l, at, SoundEvents.ROOTED_DIRT_BREAK, 2f, 0.5f);
		return true;
	}

	/** Grove of the Ancients (mastery): a ring of ancient trees heals allies all the while and strikes at foes. */
	static boolean grove(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		float r = v("nature_grove_radius");
		int life = ti("nature_grove_ticks");
		Vec3 c = ground(l, p.position());
		GroveEntity g = GroveEntity.spawn(l, GroveEntity.GROVE, p, c, r, life);
		g.power = power;
		for (int i = 0; i < 6; i++) {
			double a = i * Math.PI / 3 + 0.3;
			Vec3 at = ground(l, c.add(Math.cos(a) * r * 0.85, 0, Math.sin(a) * r * 0.85));
			GroveEntity t = GroveEntity.spawn(l, GroveEntity.TREE, p, at, 1.4f + (i % 2) * 0.3f, life);
			t.part = true;
			NatureFx.burst(l, at, 1f);
		}
		Net.shake(l, c, 32, 0.4f, 20);
		sound(l, c, SoundEvents.ROOTED_DIRT_BREAK, 3f, 0.5f);
		sound(l, c, SoundEvents.AZALEA_LEAVES_PLACE, 3f, 0.5f);
		return true;
	}

	/** Rebirth seeds per player: game time the seed wilts, the caster, the caster's power. */
	private record Seed(long until, UUID caster, float power) {}
	private static final Map<UUID, Seed> SEEDS = new HashMap<>();
	/** Players lying in a rebirth cocoon: no damage reaches them (a set, not setInvulnerable, so a logout cannot leave it stuck in the save). */
	private static final Set<UUID> COCOONED = new HashSet<>();

	public static boolean cocooned(LivingEntity e) { return COCOONED.contains(e.getUUID()); }

	/** Logout: the cocoon and the seed go with the player. */
	public static void forget(ServerPlayer p) { COCOONED.remove(p.getUUID()); SEEDS.remove(p.getUUID()); SHOT_READY.remove(p.getUUID()); HEAL_SHOWN.remove(p.getUUID()); }

	/** Rebirth (secret): a seed of life on an ally you look at (or yourself); dying while it lasts wraps you in a cocoon instead. */
	static boolean rebirth(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		ServerPlayer target = Targeting.lookEntity(p, v("nature_rebirth_range")) instanceof ServerPlayer o && friend(p, o) ? o : p;
		SEEDS.put(target.getUUID(), new Seed(l.getGameTime() + ti("nature_rebirth_ticks"), p.getUUID(), power));
		NatureFx.heal(l, target.position().add(0, 1, 0), 1.2f);
		sound(l, target.position(), SoundEvents.CHERRY_LEAVES_PLACE, 1.5f, 1.2f);
		sound(l, target.position(), com.maxi.registry.ModSounds.LIFE_HEAL, 1.5f, 1f);
		if (target != p) target.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.maxi.rebirth.seeded"), true);
		return true;
	}

	/** Called when a player would die: if a rebirth seed lies on them, they are wrapped in a cocoon and saved. */
	public static boolean tryRebirth(ServerPlayer p) {
		Seed s = SEEDS.get(p.getUUID());
		ServerLevel l = p.serverLevel();
		if (s == null || s.until() < l.getGameTime()) { SEEDS.remove(p.getUUID()); return false; }
		SEEDS.remove(p.getUUID());
		p.setHealth(1f);
		COCOONED.add(p.getUUID());
		ServerPlayer caster = l.getServer().getPlayerList().getPlayer(s.caster());
		GroveEntity c = GroveEntity.spawn(l, GroveEntity.COCOON, caster != null ? caster : p, ground(l, p.position()), 1.35f, COCOON_LIFE);
		c.setTarget(p);
		c.power = s.power();
		NatureFx.burst(l, p.position(), 1.4f);
		sound(l, p.position(), SoundEvents.ROOTED_DIRT_BREAK, 2f, 0.6f);
		sound(l, p.position(), SoundEvents.AZALEA_LEAVES_PLACE, 2f, 0.5f);
		// everyone watching the cocoon close sees it from their own eyes; the saved player gets the cutscene
		Net.cutscene(p, c.position(), COCOON_LIFE);
		return true;
	}

	/** Living rebirth seeds glimmer on their bearer. */
	public static void seedGlimmer(ServerPlayer p) {
		Seed s = SEEDS.get(p.getUUID());
		if (s != null) pollen(p.serverLevel(), p.position().add(0, 1.2, 0), 2); // quiet: it lasts 20 s, a burst every second was spam
	}

	/** Eternal spring (secret): a circle where everything grows; allies regenerate, the undead wither and slow. */
	static boolean spring(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 c = ground(l, p.position());
		GroveEntity s = GroveEntity.spawn(l, GroveEntity.SPRING, p, c, v("nature_spring_radius"), ti("nature_spring_ticks"));
		s.power = power;
		NatureFx.heal(l, c, 2f);
		sound(l, c, SoundEvents.CHERRY_LEAVES_PLACE, 2f, 0.6f);
		sound(l, c, com.maxi.registry.ModSounds.LIFE_BLOOM, 1.5f, 0.9f);
		return true;
	}

	// ---------------------------------------------------------------- lasting effects

	static void tickEffect(ServerLevel l, GroveEntity e, Entity owner) {
		if (!(owner instanceof ServerPlayer p)) return;
		int t = e.tickCount;
		switch (e.kind()) {
			case GroveEntity.SEED -> {
				Vec3 pos = e.position(), next = pos.add(e.velocity);
				e.velocity = e.velocity.add(0, -0.012, 0);
				BlockHitResult bh = l.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
				for (LivingEntity v : l.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().expandTowards(e.velocity).inflate(0.6))) {
					if (v == p || !e.hit.add(v.getId())) continue;
					if (friend(p, v)) { heal(p, v, v("nature_seed_heal")); continue; } // seeds pass through allies, healing them
					if (!SpellDamage.canHit(p, v)) continue;
					seedHit(l, e, p, v);
					e.discard();
					return;
				}
				if (bh.getType() != HitResult.Type.MISS) {
					GroveEntity.spawn(l, GroveEntity.THORNS, p, bh.getLocation(), 0.7f, 30);
					NatureFx.burst(l, bh.getLocation(), 0.5f);
					sound(l, bh.getLocation(), SoundEvents.SWEET_BERRY_BUSH_BREAK, 0.7f, 1.2f);
					e.discard();
					return;
				}
				e.setPos(next);
			}
			case GroveEntity.ROOTS -> {
				if (!(e.target() instanceof LivingEntity f) || !f.isAlive()) { if (e.targetId() >= 0) e.setLife(Math.min(e.life(), t + 8)); return; }
				f.setDeltaMovement(0, Math.min(0, f.getDeltaMovement().y), 0);
				// players are held by snapping back only when they slip away (a teleport every tick makes their screen jitter)
				double slip = f instanceof Player ? 0.36 : 0.04;
				if (f.distanceToSqr(e.getX(), f.getY(), e.getZ()) > slip) f.teleportTo(e.getX(), f.getY(), e.getZ());
				f.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 6, false, false));
				f.hurtMarked = true;
				if (t % 10 == 0) SpellDamage.hurt(f, e, p, PathType.NATURE, v("nature_roots") * e.power);
			}
			case GroveEntity.TREE -> {
				if (e.part || t < 20) return;
				float r = v("nature_tree_radius");
				if (t % 20 == 0)
					for (LivingEntity a : l.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(r, 3, r))) if (friend(p, a)) heal(p, a, v("nature_tree_heal") * e.power);
				if (t % 60 == 30) {
					Vec3 at = e.position().add((l.random.nextDouble() - 0.5) * 4, 3.6, (l.random.nextDouble() - 0.5) * 4);
					GroveEntity.spawn(l, GroveEntity.FRUIT, p, at, 0.8f, 200).power = e.power;
					sound(l, at, SoundEvents.CAVE_VINES_PICK_BERRIES, 1f, 1f);
				}
			}
			case GroveEntity.FRUIT -> {
				Vec3 below = ground(l, e.position());
				if (e.getY() > below.y + 0.05) e.setPos(e.getX(), Math.max(below.y, e.getY() - 0.18), e.getZ());
				for (Player pl : l.getEntitiesOfClass(Player.class, e.getBoundingBox().inflate(1.2))) {
					if (!friend(p, pl)) continue;
					heal(p, pl, v("nature_fruit_heal") * e.power);
					sound(l, e.position(), SoundEvents.GENERIC_EAT, 1f, 1.2f);
					e.discard();
					return;
				}
			}
			case GroveEntity.WALL -> {
				float yaw = e.getYRot() * ((float) Math.PI / 180f);
				Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), side = new Vec3(-fwd.z, 0, fwd.x);
				for (LivingEntity f : foes(p, e.position(), 4.5)) {
					Vec3 rel = f.position().subtract(e.position());
					double along = rel.dot(side), across = rel.dot(fwd);
					if (Math.abs(along) > 3.5 || Math.abs(across) > 1.0 || rel.y < -1 || rel.y > 2.8) continue;
					Vec3 push = fwd.scale(across >= 0 ? 0.55 : -0.55).add(0, 0.15, 0);
					f.setDeltaMovement(push);
					f.hurtMarked = true;
					if (e.hit.add(f.getId() * 31 + t / 10)) {
						SpellDamage.hurt(f, e, p, PathType.NATURE, v("nature_wall") * e.power);
						f.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
						sound(l, f.position(), SoundEvents.SWEET_BERRY_BUSH_BREAK, 1f, 0.7f);
					}
				}
			}
			case GroveEntity.BLOSSOM -> { if (t % 20 == 10) heal(p, p, 1f); }
			case GroveEntity.GIANT -> {
				if (t != 18) return;
				float r = e.part ? 2.5f : v("nature_giant_radius");
				float dmg = (e.part ? v("nature_grove_slam") : v("nature_giant")) * e.power;
				for (LivingEntity f : foes(p, e.position(), r)) {
					SpellDamage.hurt(f, e, p, PathType.NATURE, dmg * (float) (1 - 0.4 * f.position().distanceTo(e.position()) / r));
					SpellDamage.knock(f, e.position(), 0.6, 0.8);
				}
				NatureFx.burst(l, e.position(), r);
				Net.shake(l, e.position(), 20 + r * 3, e.part ? 0.25f : 0.6f, 10);
				sound(l, e.position(), SoundEvents.MACE_SMASH_GROUND_HEAVY, e.part ? 1f : 2f, 0.6f);
				sound(l, e.position(), SoundEvents.ROOTED_DIRT_BREAK, 2f, 0.5f);
			}
			case GroveEntity.GROVE -> {
				float r = e.size();
				if (t % 20 == 0)
					for (LivingEntity a : l.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(r, 4, r))) {
						if (!friend(p, a) || a.distanceToSqr(e) > r * r) continue;
						heal(p, a, v("nature_grove_heal") * e.power);
						a.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 0));
					}
				if (t % 25 == 0 && t > 20) {
					List<LivingEntity> fs = foes(p, e.position(), r);
					if (!fs.isEmpty()) {
						LivingEntity f = fs.get(l.random.nextInt(fs.size()));
						GroveEntity g = GroveEntity.spawn(l, GroveEntity.GIANT, p, ground(l, f.position()), 0.6f, 40);
						g.part = true;
						g.power = e.power;
						g.setYRot(l.random.nextFloat() * 360);
					}
				}
			}
			case GroveEntity.COCOON -> {
				// the saved player curls up inside, unhurt and still, until the cocoon blooms
				if (!(e.target() instanceof ServerPlayer saved) || !saved.isAlive()) return;
				saved.teleportTo(e.getX(), e.getY() + 0.1, e.getZ());
				saved.setDeltaMovement(Vec3.ZERO);
				saved.fallDistance = 0;
				if (t % 24 == 0 && t < COCOON_BLOOM) sound(l, e.position(), SoundEvents.WARDEN_HEARTBEAT, 1.2f, 1.4f);
				if (t == COCOON_BLOOM) e.setPhase(1);
				if (t == COCOON_BLOOM + 8) bloomOut(l, e, saved);
			}
			case GroveEntity.SPRING -> {
				if (t % 20 != 0) return;
				float r = e.size();
				for (LivingEntity a : l.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(r, 3, r))) {
					if (a.distanceToSqr(e) > r * r) continue;
					if (friend(p, a)) a.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 50, 1));
					else if (undead(a)) {
						a.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2));
						a.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 1));
						SpellDamage.hurt(a, e, p, PathType.NATURE, 1f * e.power);
					}
				}
				// everything planted inside grows a step
				for (int i = 0; i < 8; i++) {
					BlockPos b = BlockPos.containing(e.getX() + (l.random.nextDouble() - 0.5) * 2 * r, e.getY() + l.random.nextInt(3) - 1, e.getZ() + (l.random.nextDouble() - 0.5) * 2 * r);
					var st = l.getBlockState(b);
					if (st.getBlock() instanceof BonemealableBlock bm && !st.is(BlockTags.DIRT) && bm.isValidBonemealTarget(l, b, st)) {
						bm.performBonemeal(l, l.random, b, st);
						pollen(l, Vec3.atCenterOf(b), 3); // a plant grows: quiet motes, not the heal burst (up to 8 a second)
					}
				}
			}
			default -> {}
		}
	}

	/** Cocoon timeline in ticks: wrap (1.4 s) + a heartbeat or two, then it blooms; the cutscene covers it all. */
	static final int COCOON_BLOOM = 52, COCOON_LIFE = 90;

	/** The cocoon bursts open: the saved player stands up at half health; allies around are healed, foes thrown back. */
	static void bloomOut(ServerLevel l, GroveEntity e, ServerPlayer saved) {
		COCOONED.remove(saved.getUUID());
		saved.setHealth(Math.max(saved.getHealth(), saved.getMaxHealth() * 0.5f));
		for (var bad : List.of(MobEffects.POISON, MobEffects.WITHER, MobEffects.HUNGER, MobEffects.MOVEMENT_SLOWDOWN, MobEffects.WEAKNESS, MobEffects.BLINDNESS))
			saved.removeEffect(bad);
		saved.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 1));
		saved.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 2));
		ServerPlayer caster = e.owner() instanceof ServerPlayer c ? c : saved;
		for (LivingEntity a : l.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(6))) {
			if (a == saved) continue;
			if (friend(caster, a)) heal(caster, a, v("nature_rebirth_heal") * e.power);
			else if (SpellDamage.canHit(caster, a)) SpellDamage.knock(a, e.position(), 1.4, 0.5);
		}
		NatureFx.heal(l, e.position().add(0, 1, 0), 2.5f);
		NatureFx.burst(l, e.position().add(0, 1.5, 0), 2.5f);
		Net.shake(l, e.position(), 24, 0.4f, 12);
		sound(l, e.position(), SoundEvents.CHERRY_LEAVES_PLACE, 3f, 0.6f);
		sound(l, e.position(), SoundEvents.TOTEM_USE, 0.8f, 1.3f);
		sound(l, e.position(), com.maxi.registry.ModSounds.LIFE_BLOOM, 2f, 0.8f);
	}

	static void onEnd(ServerLevel l, GroveEntity e, Entity owner) {
		if (e.kind() == GroveEntity.COCOON && e.target() instanceof ServerPlayer saved) COCOONED.remove(saved.getUUID());
	}

	/** Every second: sap refills (faster among plants). */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.NATURE)) return;
		ServerLevel l = p.serverLevel();
		int plants = 0;
		BlockPos c = p.blockPosition();
		for (BlockPos b : BlockPos.betweenClosed(c.offset(-3, -2, -3), c.offset(3, 3, 3))) {
			var st = l.getBlockState(b);
			if (st.is(BlockTags.LEAVES) || st.is(BlockTags.FLOWERS) || st.is(BlockTags.SAPLINGS) || st.is(net.minecraft.world.level.block.Blocks.SHORT_GRASS) || st.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) plants++;
		}
		float rate = (v("nature_sap_regen") + Math.min(plants, 40) * v("nature_sap_regen_per_plant")) * (d.unlocked.contains("nature_p_regen") ? 2f : 1f);
		d.sap = Math.min(d.maxSap(), d.sap + rate * (float) Config.D.resources.regenMultiplier);
		d.dirty = true;
	}

	/** Server stop: per-player and per-entity state keyed by game time or entity id must not leak into the next world. */
	public static void clearState() { SHOT_READY.clear(); SEEDS.clear(); COCOONED.clear(); HEAL_SHOWN.clear(); }
}
