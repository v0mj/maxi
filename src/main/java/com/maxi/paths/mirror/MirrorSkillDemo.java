package com.maxi.paths.mirror;

import com.maxi.magic.*;
import com.maxi.net.Net;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Dev scenes of the Task 4 skills (run through LightDemo, {@code /maxi demo show <name>}); the husks of the stage are put where each scene needs them:
 * <ul>
 *   <li>{@code mirror_shards}: a fan at the middle foe, then a fan at the floor (the blades glance off it once, then splash);</li>
 *   <li>{@code mirror_shards_echo}: the doubles first, then the fan (the doubles throw their own);</li>
 *   <li>{@code mirror_wall}: the foes stand far off and loose arrows at you, the wall throws them back at their shooters;</li>
 *   <li>{@code mirror_lance}: a light foe nine blocks off is stabbed and reeled in (held); a second stab at a heavy one pulls you to it;</li>
 *   <li>{@code mirror_lance_echo}: the doubles first, then the stab (they stab too);</li>
 *   <li>{@code mirror_prison}: the box closes round the middle foe, the foe looses an arrow and strikes at you (both turn on it) while
 *       its reflections step out and punch;</li>
 *   <li>{@code mirror_flow}: the doubles, then a flow to a spot ahead (under the foes), then a flow into a double (swap).</li>
 *   <li>{@code mirror_bloom}: eight husks stand in a spiral round you, 4 to 11 blocks out; the bloom strikes them one after another (statues, then they fall).</li>
 * </ul>
 */
public final class MirrorSkillDemo {
	private MirrorSkillDemo() {}

	private static final Set<String> NAMES = Set.of("mirror_shards", "mirror_shards_echo", "mirror_wall", "mirror_lance", "mirror_lance_echo", "mirror_prison", "mirror_flow", "mirror_bloom");

	public static boolean handles(String what) { return NAMES.contains(what); }

	/** foes: the husks LightDemo put in front of the player (mid is the middle one). */
	public static void run(ServerPlayer p, ServerLevel l, LivingEntity mid, List<Mob> foes, String what) {
		switch (what) {
			case "mirror_shards" -> shards(p, l, foes, false);
			case "mirror_shards_echo" -> shards(p, l, foes, true);
			case "mirror_wall" -> wall(p, l, foes);
			case "mirror_lance" -> lance(p, l, foes, false);
			case "mirror_lance_echo" -> lance(p, l, foes, true);
			case "mirror_prison" -> prison(p, l, foes);
			case "mirror_flow" -> flow(p, l, foes);
			case "mirror_bloom" -> bloom(p, l, foes);
			default -> {}
		}
	}

	// ---------------------------------------------------------------- helpers

	private static Vec3 fwd(ServerPlayer p) { return Vec3.directionFromRotation(0, p.getYRot()).multiply(1, 0, 1).normalize(); }

	/** The foes in a row dist blocks ahead (the stage is flat at the player's feet); the middle one is dead ahead. */
	private static void spread(ServerPlayer p, List<Mob> foes, double dist, double gap) {
		Vec3 f = fwd(p), side = new Vec3(-f.z, 0, f.x);
		for (int i = 0; i < foes.size(); i++) {
			Vec3 at = p.position().add(f.scale(dist + (i % 2 == 0 ? 0 : 1.5))).add(side.scale((i - (foes.size() - 1) / 2.0) * gap));
			foes.get(i).moveTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0);
		}
	}

	private static void look(ServerPlayer p, LivingEntity at) {
		if (at != null && at.isAlive()) p.lookAt(EntityAnchorArgument.Anchor.EYES, at.getEyePosition());
	}

	private static void fill(ServerPlayer p, MagicData d, Skill s) {
		d.mercury = d.maxMercury();
		d.cooldowns.remove(s.id());
	}

	/** The way a player casts it: aim, fill the mercury, cast, play the pose. */
	private static void cast(ServerPlayer p, String id, LivingEntity aim) {
		if (!p.isAlive()) return;
		look(p, aim);
		Skill s = Skills.get(id);
		MagicData d = MagicState.get(p);
		fill(p, d, s);
		if (s.fn().cast(p, d, d.power(s.path())) && s.pose() != Pose.NONE) Net.pose(p, s.pose().ordinal(), s.poseTicks(), s.id());
	}

	/** A held skill the way a player holds it (slot 5) for hold ticks. */
	private static void hold(ServerPlayer p, String id, LivingEntity aim, int hold) {
		if (!p.isAlive()) return;
		look(p, aim);
		Skill s = Skills.get(id);
		MagicData d = MagicState.get(p);
		fill(p, d, s);
		d.bar[4] = id;
		MagicServer.startChannel(p, 4);
		Scheduler.after(hold, () -> MagicServer.stopChannel(p));
	}

	private static void arrow(ServerLevel l, LivingEntity from, Vec3 to, double speed) {
		if (!from.isAlive()) return;
		var arrow = new Arrow(l, from, new ItemStack(Items.ARROW), null);
		Vec3 d = to.subtract(from.getEyePosition());
		arrow.setPos(from.getEyePosition().add(d.normalize().scale(0.8)));
		arrow.shoot(d.x, d.y + d.horizontalDistance() * 0.04, d.z, (float) speed, 0);
		l.addFreshEntity(arrow);
		l.playSound(null, from.blockPosition(), net.minecraft.sounds.SoundEvents.SKELETON_SHOOT, net.minecraft.sounds.SoundSource.HOSTILE, 1f, 1f);
	}

	// ---------------------------------------------------------------- the scenes

	private static void shards(ServerPlayer p, ServerLevel l, List<Mob> foes, boolean doubles) {
		spread(p, foes, 9, 2.4);
		Mob mid = foes.get(foes.size() / 2);
		int t0 = 8;
		if (doubles) {
			Scheduler.after(2, () -> { MagicData d = MagicState.get(p); d.mercury = d.maxMercury(); MirrorDoubles.cast(p, d, 1f); });
			t0 = 34;
		}
		// 1: a fan at the foe
		Scheduler.after(t0, () -> cast(p, "mirror_shards", mid));
		// 2: a fan at the floor: it glances off once and splashes
		Scheduler.after(t0 + 40, () -> {
			Vec3 spot = p.position().add(fwd(p).scale(7));
			p.lookAt(EntityAnchorArgument.Anchor.EYES, spot);
			cast(p, "mirror_shards", null);
		});
	}

	private static void wall(ServerPlayer p, ServerLevel l, List<Mob> foes) {
		spread(p, foes, 13, 2.6);
		Mob mid = foes.get(foes.size() / 2);
		Scheduler.after(8, () -> cast(p, "mirror_wall", mid));
		// the foes loose arrows at you, one after another
		Scheduler.repeat(40, 7, 10, i -> {
			Mob from = foes.get(i % foes.size());
			arrow(l, from, p.position().add(0, 1.2, 0), 1.7);
			return p.isAlive();
		});
	}

	private static void lance(ServerPlayer p, ServerLevel l, List<Mob> foes, boolean doubles) {
		spread(p, foes, 9, 3.0);
		// the light foe: ordinary health, it can be pulled (the stage husks are made boss-like, which the lance would rather be pulled to)
		Mob light = foes.get(foes.size() / 2);
		light.setNoAi(false);
		light.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
		light.setHealth(60);
		light.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
		Mob heavy = foes.get(0);
		int t0 = 8;
		if (doubles) {
			Scheduler.after(2, () -> { MagicData d = MagicState.get(p); d.mercury = d.maxMercury(); MirrorDoubles.cast(p, d, 1f); });
			t0 = 34;
		}
		// 1: the stab, held on: the light foe is drawn to you
		Scheduler.after(t0, () -> hold(p, "mirror_lance", light, 30));
		// 2: the stab at the heavy one, held on: you are drawn to it
		Scheduler.after(t0 + 60, () -> hold(p, "mirror_lance", heavy, 30));
	}

	private static void prison(ServerPlayer p, ServerLevel l, List<Mob> foes) {
		spread(p, foes, 7, 3.2);
		Mob mid = foes.get(foes.size() / 2);
		Scheduler.after(8, () -> cast(p, "mirror_prison", mid));
		// the prisoner looses an arrow and strikes: both turn on it
		Scheduler.after(48, () -> {
			if (!mid.isAlive() || !p.isAlive()) return;
			Vec3 out = fwd(p).scale(8);
			arrow(l, mid, mid.getEyePosition().add(out), 1.5);
		});
		Scheduler.after(56, () -> {
			if (!mid.isAlive() || !p.isAlive()) return;
			p.setGameMode(GameType.SURVIVAL);
			p.setHealth(p.getMaxHealth());
			p.invulnerableTime = 0;
			p.hurt(l.damageSources().mobAttack(mid), 6f);
		});
		Scheduler.after(80, () -> { p.setGameMode(GameType.CREATIVE); p.setHealth(p.getMaxHealth()); });
	}

	private static void flow(ServerPlayer p, ServerLevel l, List<Mob> foes) {
		spread(p, foes, 7, 2.6);
		Scheduler.after(2, () -> { MagicData d = MagicState.get(p); d.mercury = d.maxMercury(); MirrorDoubles.cast(p, d, 1f); });
		// 1: run ahead, under the foes
		Scheduler.after(34, () -> {
			Vec3 spot = p.position().add(fwd(p).scale(13));
			p.lookAt(EntityAnchorArgument.Anchor.FEET, spot);
			cast(p, "mirror_flow", null);
		});
		// 2: back into a double (a swap)
		Scheduler.after(100, () -> {
			var ds = MirrorDoubles.standing(p);
			if (ds.isEmpty()) return;
			MirrorDouble m = ds.get(0);
			p.lookAt(EntityAnchorArgument.Anchor.EYES, m.position().add(0, 1.0, 0));
			cast(p, "mirror_flow", null);
		});
	}

	/** Eight still husks in a spiral round the walker (each at its own distance, so the front strikes them one after another), then the cast. */
	private static void bloom(ServerPlayer p, ServerLevel l, List<Mob> foes) {
		List<Mob> ring = new ArrayList<>(foes);
		while (ring.size() < 8) {
			Mob m = EntityType.HUSK.create(l);
			if (m == null) break;
			m.setPersistenceRequired();
			m.setNoAi(true);
			m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
			m.setHealth(400);
			l.addFreshEntity(m);
			ring.add(m);
		}
		int n = ring.size();
		for (int i = 0; i < n; i++) {
			double a = 0.4 + i * (Math.PI * 2 / n), r = 4.0 + i * (7.0 / Math.max(1, n - 1));
			double x = p.getX() + Math.cos(a) * r, z = p.getZ() + Math.sin(a) * r;
			Mob m = ring.get(i);
			m.moveTo(x, p.getY(), z, (float) Math.toDegrees(a) + 90f, 0);
			m.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
		}
		// still for the first ticks; then with their AI on (speed 0), so a statue that is let go gets its AI back and falls
		Scheduler.after(10, () -> { for (Mob m : ring) if (m.isAlive()) m.setNoAi(false); cast(p, "mirror_bloom", null); });
	}
}
