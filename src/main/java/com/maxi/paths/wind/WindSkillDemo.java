package com.maxi.paths.wind;

import com.maxi.magic.*;
import com.maxi.net.Net;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Dev scenes of the Task 3 wind skills (LightDemo, {@code /maxi demo show <name>}); {@code <name>_storm} presets the momentum to
 * 100 right before the cast, so it is the storm version. The foes stand still (speed 0) but have their AI, so pushes move them.
 * <ul>
 *   <li>{@code wind_palm}: three vindicators close in front, the three blows (the third the hurricane push when storm).</li>
 *   <li>{@code wind_dash}: a dash along the ground, then a jump and the second jump in the air. Storm: from 8 blocks back, three
 *       dashes through a row of husks that fly up.</li>
 *   <li>{@code wind_ward}: husks loose arrows at you (flung aside; storm: back at them), a vindicator strikes and is thrown back.</li>
 *   <li>{@code wind_breath}: a vindicator 7 blocks ahead is lifted and choked for 4 s, a husk beside it is left alone. Storm: three
 *       vindicators and a husk (held only, undead) in the cone, one vindicator outside it.</li>
 *   <li>{@code wind_sickle}: three husks in a line (it goes through all); storm adds two to the sides for the fan.</li>
 *   <li>{@code wind_tornado}: four husks ahead, the funnel wanders over them, lifts, spins and throws them out.</li>
 *   <li>{@code wind_burst}: five husks in a half ring 3-4 blocks out; storm: the second ring throws them up.</li>
 * </ul>
 */
public final class WindSkillDemo {
	private WindSkillDemo() {}

	private static final Set<String> SKILLS = Set.of("wind_palm", "wind_dash", "wind_ward", "wind_breath", "wind_sickle", "wind_tornado", "wind_burst");

	public static boolean handles(String what) {
		return SKILLS.contains(what) || (what.endsWith("_storm") && SKILLS.contains(what.substring(0, what.length() - 6)));
	}

	/** stage: where the player stands, yaw: the way they face (the demo camera looks along it). */
	public static void run(ServerPlayer p, ServerLevel l, Vec3 stage, float yaw, String what) {
		boolean storm = what.endsWith("_storm");
		String id = storm ? what.substring(0, what.length() - 6) : what;
		for (Mob m : l.getEntitiesOfClass(Mob.class, new AABB(stage, stage).inflate(48), x -> x instanceof Enemy)) m.discard();
		// a Sturmgestalt, crown or spirit left over from an earlier scene would spill into this one
		WindForm.stop(p);
		WindStorm.stopCrown(p);
		WindSpirit.removeAll(p);
		Vec3 f = fwd(yaw), s = side(yaw);
		switch (id) {
			case "wind_palm" -> {
				List<Mob> foes = List.of(mob(l, stage, yaw, EntityType.VINDICATOR, 2.6, -1), mob(l, stage, yaw, EntityType.VINDICATOR, 3.2, 0), mob(l, stage, yaw, EntityType.VINDICATOR, 2.8, 1));
				int[] at = {15, 25, 37};
				for (int i = 0; i < 3; i++) {
					int k = i;
					Scheduler.after(at[i], () -> {
						look(p, foes.get(1).getEyePosition());
						if (k == 2 && storm) stormReady(p);
						WindSkills.palm(p);
					});
				}
			}
			case "wind_dash" -> {
				if (storm) {
					Vec3 back = stage.subtract(f.scale(8));
					p.teleportTo(l, back.x, back.y, back.z, yaw, 8f);
					mob(l, stage, yaw, EntityType.HUSK, -2, 0.8);
					mob(l, stage, yaw, EntityType.HUSK, 4, -0.8);
					mob(l, stage, yaw, EntityType.HUSK, 10, 0.8);
					Scheduler.after(15, () -> { look(p, p.getEyePosition().add(f.scale(10))); cast(p, id, true); });
				} else {
					mob(l, stage, yaw, EntityType.HUSK, 5, 2.5);
					mob(l, stage, yaw, EntityType.HUSK, 9, -2.5);
					Scheduler.after(15, () -> { look(p, p.getEyePosition().add(f.scale(10))); cast(p, id, false); });
					// a jump, then the second jump in the air
					Scheduler.after(45, () -> { p.setDeltaMovement(0, 0.5, 0); p.hurtMarked = true; });
					Scheduler.after(52, () -> { look(p, p.getEyePosition().add(f.scale(10))); cast(p, id, false); });
				}
			}
			case "wind_ward" -> {
				List<Mob> archers = List.of(mob(l, stage, yaw, EntityType.HUSK, 9, -3), mob(l, stage, yaw, EntityType.HUSK, 10, 0), mob(l, stage, yaw, EntityType.HUSK, 9, 3));
				Mob brute = mob(l, stage, yaw, EntityType.VINDICATOR, 1.8, 0.6);
				Scheduler.after(15, () -> { look(p, archers.get(1).getEyePosition()); cast(p, id, storm); });
				// blows only land on a survival player: survival while the vortex stands
				// (Resistance V: the blows still arrive, the vortex still answers them, but nothing hurts)
				Scheduler.after(24, () -> { p.setGameMode(GameType.SURVIVAL); p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 75, 4, false, false)); });
				Scheduler.repeat(28, 6, 10, i -> {
					Mob from = archers.get(i % archers.size());
					if (from.isAlive() && p.isAlive()) arrow(l, from, p.getEyePosition());
					return true;
				});
				for (int t : new int[]{40, 66}) Scheduler.after(t, () -> {
					if (!brute.isAlive() || !p.isAlive()) return;
					brute.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
					p.invulnerableTime = 0;
					p.hurt(l.damageSources().mobAttack(brute), 2f);
					p.setDeltaMovement(Vec3.ZERO);
					p.hurtMarked = true; // no knockback off the stage
				});
				Scheduler.after(95, () -> { p.heal(40); p.setGameMode(GameType.CREATIVE); });
			}
			case "wind_breath" -> {
				Mob target;
				if (storm) {
					target = mob(l, stage, yaw, EntityType.VINDICATOR, 8, 0.6);
					mob(l, stage, yaw, EntityType.VINDICATOR, 6, -1.2);
					mob(l, stage, yaw, EntityType.VINDICATOR, 10, 1.4);
					mob(l, stage, yaw, EntityType.HUSK, 7, 0.2); // undead: held, not choked
					mob(l, stage, yaw, EntityType.VINDICATOR, 5, 5); // outside the cone
				} else {
					target = mob(l, stage, yaw, EntityType.VINDICATOR, 7, 0);
					mob(l, stage, yaw, EntityType.HUSK, 8, 3);
				}
				Scheduler.after(15, () -> {
					look(p, target.getEyePosition());
					MagicData d = MagicState.get(p);
					fill(p, d, id);
					if (storm) stormReady(p);
					d.bar[4] = id;
					MagicServer.startChannel(p, 4);
					Scheduler.after(85, () -> MagicServer.stopChannel(p));
				});
			}
			case "wind_sickle" -> {
				List<Mob> row = new ArrayList<>(List.of(mob(l, stage, yaw, EntityType.HUSK, 6, 0.3), mob(l, stage, yaw, EntityType.HUSK, 10, -0.3), mob(l, stage, yaw, EntityType.HUSK, 14, 0.3)));
				if (storm) { mob(l, stage, yaw, EntityType.HUSK, 10, -2.6); mob(l, stage, yaw, EntityType.HUSK, 10, 2.6); }
				Scheduler.after(15, () -> { look(p, row.get(1).getEyePosition()); cast(p, id, storm); });
			}
			case "wind_tornado" -> {
				mob(l, stage, yaw, EntityType.HUSK, 6, -2.5);
				mob(l, stage, yaw, EntityType.HUSK, 7, 2);
				mob(l, stage, yaw, EntityType.HUSK, 9, 0);
				mob(l, stage, yaw, EntityType.HUSK, 11, -1);
				Scheduler.after(15, () -> { look(p, p.getEyePosition().add(f.scale(10)).add(0, -1.5, 0)); cast(p, id, storm); });
			}
			case "wind_burst" -> {
				mob(l, stage, yaw, EntityType.HUSK, 3, -3);
				mob(l, stage, yaw, EntityType.HUSK, 4, 0);
				mob(l, stage, yaw, EntityType.HUSK, 3, 3);
				mob(l, stage, yaw, EntityType.HUSK, 0.5, -4);
				mob(l, stage, yaw, EntityType.HUSK, 0.5, 4);
				Scheduler.after(15, () -> { look(p, p.getEyePosition().add(f.scale(10)).add(0, -2, 0)); cast(p, id, storm); });
			}
			default -> {}
		}
	}

	// ---------------------------------------------------------------- helpers

	private static Vec3 fwd(float yawDeg) {
		double y = Math.toRadians(yawDeg);
		return new Vec3(-Math.sin(y), 0, Math.cos(y));
	}

	private static Vec3 side(float yawDeg) { Vec3 f = fwd(yawDeg); return new Vec3(-f.z, 0, f.x); }

	/** A sturdy foe that stands still (speed 0) but keeps its AI, so it can be pushed, lifted and spun. */
	private static Mob mob(ServerLevel l, Vec3 stage, float yaw, EntityType<? extends Mob> type, double ahead, double aside) {
		Vec3 a = stage.add(fwd(yaw).scale(ahead)).add(side(yaw).scale(aside));
		Mob m = type.create(l);
		if (m == null) throw new IllegalStateException("no " + type);
		BlockPos g = Targeting.ground(l, a.x, a.y + 2, a.z);
		m.moveTo(a.x, g == null ? a.y : g.getY() + 1, a.z, yaw + 180, 0);
		m.setPersistenceRequired();
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
		m.setHealth(400);
		m.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
		l.addFreshEntity(m);
		return m;
	}

	private static void look(ServerPlayer p, Vec3 at) { p.lookAt(EntityAnchorArgument.Anchor.EYES, at); }

	private static void fill(ServerPlayer p, MagicData d, String id) {
		d.breath = d.maxBreath();
		d.cooldowns.remove(id);
		d.dirty = true;
	}

	/** Momentum to 100: the next wind skill is its storm version. */
	private static void stormReady(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		d.momentum = d.maxMomentum();
		d.stormReady = true;
		d.dirty = true;
	}

	/** The way a player casts it: full breath, no cooldown, (storm), cast, the pose. */
	private static void cast(ServerPlayer p, String id, boolean storm) {
		if (!p.isAlive()) return;
		Skill s = Skills.get(id);
		MagicData d = MagicState.get(p);
		fill(p, d, id);
		if (storm) stormReady(p);
		if (s.fn().cast(p, d, d.power(s.path())) && s.pose() != Pose.NONE) Net.pose(p, s.pose().ordinal(), s.poseTicks(), s.id());
	}

	private static void arrow(ServerLevel l, LivingEntity from, Vec3 to) {
		Arrow a = new Arrow(l, from, new ItemStack(Items.ARROW), null);
		Vec3 d = to.subtract(from.getEyePosition());
		a.setPos(from.getEyePosition().add(d.normalize().scale(0.8)));
		a.shoot(d.x, d.y + d.horizontalDistance() * 0.04, d.z, 1.8f, 0);
		l.addFreshEntity(a);
		l.playSound(null, from.blockPosition(), net.minecraft.sounds.SoundEvents.SKELETON_SHOOT, net.minecraft.sounds.SoundSource.HOSTILE, 1f, 1f);
	}
}
