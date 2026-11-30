package com.maxi.paths.light;

import com.maxi.magic.*;
import com.maxi.net.Net;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Dev showcase (/maxi demo light): spawns foes and casts every Light skill in turn, for filming. */
public final class LightDemo {
	private LightDemo() {}

	public static void run(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		MagicData d = MagicState.get(p);
		d.paths.removeIf(x -> x == null);
		if (!d.has(PathType.LIGHT)) d.paths.add(PathType.LIGHT);
		for (SkillNode n : Skills.of(PathType.LIGHT)) d.unlocked.add(n.id());
		d.light = d.maxLight();
		d.dirty = true;
		p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		p.getAbilities().flying = false;
		p.onUpdateAbilities();
		BlockPos.MutableBlockPos gp = p.blockPosition().mutable();
		while (gp.getY() > l.getMinBuildHeight() && l.getBlockState(gp.below()).getCollisionShape(l, gp.below()).isEmpty()) gp.move(0, -1, 0);
		p.teleportTo(l, gp.getX() + 0.5, gp.getY(), gp.getZ() + 0.5, p.getYRot(), 10f);
		for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40), x -> x instanceof Enemy)) m.discard();
		for (LightEntity t : l.getEntitiesOfClass(LightEntity.class, p.getBoundingBox().inflate(60))) t.discard();
		float yaw = p.getYRot() * ((float) Math.PI / 180f);
		Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), side = new Vec3(-fwd.z, 0, fwd.x);
		Vec3 o = new Vec3(gp.getX() + 0.5, gp.getY(), gp.getZ() + 0.5);
		List<Mob> foes = new ArrayList<>();
		Vec3[] at = {o.add(fwd.scale(8)).add(side.scale(-3)), o.add(fwd.scale(9)).add(side.scale(2)), o.add(fwd.scale(10)), o.add(fwd.scale(12)).add(side.scale(-2)), o.add(fwd.scale(12)).add(side.scale(3)), o.add(fwd.scale(14))};
		for (Vec3 a : at) {
			Mob m = EntityType.HUSK.create(l);
			if (m == null) continue;
			BlockPos g = Targeting.ground(l, a.x, a.y + 2, a.z);
			m.moveTo(a.x, g == null ? a.y : g.getY() + 1, a.z, p.getYRot() + 180, 0);
			m.setPersistenceRequired();
			m.setNoAi(true);
			m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
			m.setHealth(400);
			l.addFreshEntity(m);
			foes.add(m);
		}
		cast(p, 20, "light_ray", foes.get(0));
		cast(p, 40, "light_ray", foes.get(1));
		cast(p, 60, "light_flash", null);
		cast(p, 90, "light_prism", foes.get(2));
		cast(p, 150, "light_dash", foes.get(3));
		Scheduler.after(158, () -> LightSkills.slash(p));
		Scheduler.after(166, () -> LightSkills.slash(p));
		Scheduler.after(174, () -> LightSkills.slash(p));
		cast(p, 184, "light_lance", null);
		Scheduler.after(205, () -> p.lookAt(EntityAnchorArgument.Anchor.EYES, p.getEyePosition().add(fwd.scale(-10)).add(side.scale(3))));
		cast(p, 208, "light_mirror", null);
		Scheduler.after(225, () -> p.lookAt(EntityAnchorArgument.Anchor.EYES, foes.get(4).position().add(0, 1, 0)));
		cast(p, 240, "light_halo", null);
		Scheduler.repeat(262, 1, 45, i -> {
			LivingEntity t = foes.get(4);
			if (t.isAlive()) p.lookAt(EntityAnchorArgument.Anchor.EYES, t.position().add(Math.sin(i * 0.12) * 3, 1, 0));
			Skill s = Skills.get("light_beam");
			if (i == 0) Net.pose(p, s.pose().ordinal(), 45, s.id());
			s.channel().tick(p, MagicState.get(p), 1f, i);
			return true;
		});
		cast(p, 315, "light_dawn", null);
		cast(p, 360, "light_sun", null);
		cast(p, 470, "light_flight", null);
		Scheduler.repeat(474, 1, 70, i -> {
			// a rising loop through the air, as light
			double a = i * 0.09;
			Vec3 fly = o.add(fwd.scale(6)).add(fwd.scale(-Math.cos(a) * 6)).add(side.scale(Math.sin(a) * 6)).add(0, 1 + i * 0.07, 0);
			p.teleportTo(fly.x, fly.y, fly.z);
			return true;
		});
		Scheduler.after(600, () -> { for (Mob m : foes) if (m.isAlive()) m.discard(); });
	}

	/** Dev close-up (/maxi demo m1): two foes right in front, a string of light-sword cuts. */
	public static void m1(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.LIGHT)) d.paths.add(PathType.LIGHT);
		d.dirty = true;
		p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		p.getAbilities().flying = false;
		p.onUpdateAbilities();
		LightSkills.giveSword(p);
		BlockPos.MutableBlockPos gp = p.blockPosition().mutable();
		while (gp.getY() > l.getMinBuildHeight() && l.getBlockState(gp.below()).getCollisionShape(l, gp.below()).isEmpty()) gp.move(0, -1, 0);
		p.teleportTo(l, gp.getX() + 0.5, gp.getY(), gp.getZ() + 0.5, p.getYRot(), 5f);
		for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40), x -> x instanceof Enemy)) m.discard();
		float yaw = p.getYRot() * ((float) Math.PI / 180f);
		Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), side = new Vec3(-fwd.z, 0, fwd.x);
		Vec3 o = new Vec3(gp.getX() + 0.5, gp.getY(), gp.getZ() + 0.5);
		List<Mob> foes = new ArrayList<>();
		for (int i = -1; i <= 1; i += 2) {
			Mob m = EntityType.HUSK.create(l);
			if (m == null) continue;
			Vec3 a = o.add(fwd.scale(2.6)).add(side.scale(i * 0.9));
			m.moveTo(a.x, o.y, a.z, p.getYRot() + 180, 0);
			m.setNoAi(true);
			m.setPersistenceRequired();
			m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
			m.setHealth(400);
			l.addFreshEntity(m);
			foes.add(m);
		}
		for (int i = 0; i < 16; i++) {
			Scheduler.after(20 + i * 10, () -> {
				p.lookAt(EntityAnchorArgument.Anchor.EYES, o.add(fwd.scale(2.6)).add(0, 1.2, 0));
				p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
				LightSkills.slash(p);
			});
		}
		Scheduler.after(200, () -> { for (Mob m : foes) if (m.isAlive()) m.discard(); });
	}

	private static Vec3 stage;

	/** Lays (or removes) the showcase floor round the stage. */
	private static void platform(ServerLevel l, boolean place) {
		BlockPos c = BlockPos.containing(stage.x, stage.y - 1, stage.z);
		var state = place ? net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE.defaultBlockState() : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
		for (BlockPos b : BlockPos.betweenClosed(c.offset(-22, 0, -22), c.offset(22, 0, 22))) l.setBlock(b, state, 2);
	}
	private static float stageYaw;

	/**
	 * Dev showcase scene (/maxi demo show <skill>): back to the same spot each time, five fresh foes
	 * in front, then just that one ability. "m1" swings the light sword; "reset" picks a new spot.
	 */
	public static void show(ServerPlayer p, String what) {
		ServerLevel l = p.serverLevel();
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.LIGHT)) d.paths.add(PathType.LIGHT);
		for (SkillNode n : Skills.of(PathType.LIGHT)) d.unlocked.add(n.id());
		d.light = d.maxLight();
		d.dirty = true;
		p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		p.getAbilities().flying = false;
		p.onUpdateAbilities();
		p.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
		if (what.equals("cleanup")) { platform(l, false); stage = null; return; }
		if (stage == null || what.equals("reset")) {
			// a clean studio: a flat dark floor high in the sky, nothing to block the cameras
			if (stage != null) platform(l, false);
			stage = new Vec3(Math.floor(p.getX()) + 0.5, 200, Math.floor(p.getZ()) + 0.5);
			stageYaw = Math.round(p.getYRot() / 90f) * 90f;
			platform(l, true);
			if (what.equals("reset")) { p.teleportTo(l, stage.x, stage.y, stage.z, stageYaw, 8f); return; }
		}
		Vec3 o = stage;
		p.teleportTo(l, o.x, o.y, o.z, stageYaw, 8f);
		for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(48), x -> x instanceof Enemy)) m.discard();
		for (LightEntity t : l.getEntitiesOfClass(LightEntity.class, p.getBoundingBox().inflate(60))) t.discard();
		float yaw = stageYaw * ((float) Math.PI / 180f);
		Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), side = new Vec3(-fwd.z, 0, fwd.x);
		boolean close = what.equals("m1") || what.equals("light_lance") || what.equals("light_halo");
		List<Mob> foes = new ArrayList<>();
		Vec3[] at = close
				? new Vec3[]{o.add(fwd.scale(2.6)).add(side.scale(-0.9)), o.add(fwd.scale(2.6)).add(side.scale(0.9)), o.add(fwd.scale(2.2)).add(side.scale(2.2))}
				: new Vec3[]{o.add(fwd.scale(8)).add(side.scale(-3)), o.add(fwd.scale(9)).add(side.scale(2)), o.add(fwd.scale(10)), o.add(fwd.scale(12)).add(side.scale(-2)), o.add(fwd.scale(12)).add(side.scale(3))};
		for (Vec3 a : at) {
			Mob m = EntityType.HUSK.create(l);
			if (m == null) continue;
			BlockPos g = Targeting.ground(l, a.x, a.y + 2, a.z);
			m.moveTo(a.x, g == null ? a.y : g.getY() + 1, a.z, stageYaw + 180, 0);
			m.setPersistenceRequired();
			m.setNoAi(true);
			m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
			m.setHealth(400);
			l.addFreshEntity(m);
			foes.add(m);
		}
		Mob mid = foes.get(Math.min(2, foes.size() - 1));
		switch (what) {
			case "m1" -> {
				LightSkills.giveSword(p);
				for (int i = 0; i < 8; i++) Scheduler.after(15 + i * 10, () -> {
					p.lookAt(EntityAnchorArgument.Anchor.EYES, o.add(fwd.scale(2.6)).add(0, 1.2, 0));
					p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
					LightSkills.slash(p);
				});
			}
			case "light_lance" -> {
				LightSkills.giveSword(p);
				cast(p, 20, "light_lance", foes.get(0));
				cast(p, 50, "light_lance", foes.get(1));
			}
			case "light_beam" -> Scheduler.repeat(15, 1, 55, i -> {
				LivingEntity t = foes.get(i < 27 ? 0 : 4);
				if (t.isAlive()) p.lookAt(EntityAnchorArgument.Anchor.EYES, t.position().add(Math.sin(i * 0.15) * 2, 1, 0));
				Skill s = Skills.get("light_beam");
				if (i == 0) Net.pose(p, s.pose().ordinal(), 55, s.id());
				s.channel().tick(p, MagicState.get(p), 1f, i);
				return true;
			});
			case "light_mirror" -> {
				Scheduler.after(14, () -> p.lookAt(EntityAnchorArgument.Anchor.EYES, p.getEyePosition().add(fwd.scale(10)).add(side.scale(6)).add(0, -2.6, 0)));
				cast(p, 16, "light_mirror", null);
				Scheduler.after(44, () -> p.lookAt(EntityAnchorArgument.Anchor.EYES, o.add(0, 1.6, 0)));
				cast(p, 48, "light_mirror", null);
			}
			case "light_dash" -> { cast(p, 15, "light_dash", mid); cast(p, 50, "light_dash", foes.get(4)); }
			case "light_ray" -> { cast(p, 15, "light_ray", foes.get(0)); cast(p, 35, "light_ray", mid); cast(p, 55, "light_ray", foes.get(4)); }
			case "light_flight" -> {
				cast(p, 10, "light_flight", null);
				Scheduler.repeat(14, 1, 100, i -> {
					double a = i * 0.07;
					Vec3 fly = o.add(fwd.scale(6)).add(fwd.scale(-Math.cos(a) * 6)).add(side.scale(Math.sin(a) * 6)).add(0, 1.5 + Math.sin(i * 0.06) * 2.5, 0);
					p.teleportTo(fly.x, fly.y, fly.z);
					return true;
				});
				cast(p, 116, "light_flight", null);
			}
			default -> cast(p, 15, what, mid);
		}
		Scheduler.after(240, () -> { for (Mob m : foes) if (m.isAlive()) m.discard(); });
	}

	static void cast(ServerPlayer p, int delay, String id, LivingEntity look) {
		Scheduler.after(delay, () -> {
			if (look != null && look.isAlive()) p.lookAt(EntityAnchorArgument.Anchor.EYES, look.position().add(0, look.getBbHeight() * 0.6, 0));
			Skill s = Skills.get(id);
			MagicData d = MagicState.get(p);
			Net.pose(p, s.pose().ordinal(), s.poseTicks(), s.id());
			s.fn().cast(p, d, d.power(PathType.LIGHT));
		});
	}
}
