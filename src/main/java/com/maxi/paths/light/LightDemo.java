package com.maxi.paths.light;

import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.registry.ModItems;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Dev demos for the paladin, driven through run/maxi_dev.txt when filming:
 * /maxi demo light (every spell in turn), /maxi demo m1 (the hammer combo),
 * /maxi demo show <skill|m1|reset|cleanup> (one ability on a dark stage at y=200 with fresh foes).
 */
public final class LightDemo {
	private LightDemo() {}

	private static Vec3 stage;
	private static float stageYaw;

	/** Gives the player the whole Light path, a full light bar and the hammer. */
	static void prepare(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.LIGHT)) d.paths.add(PathType.LIGHT);
		for (SkillNode n : Skills.of(PathType.LIGHT)) d.unlocked.add(n.id());
		d.light = d.maxLight();
		d.dirty = true;
		if (!p.getMainHandItem().is(ModItems.LIGHT_HAMMER)) Paladin.giveHammer(p);
	}

	static void cast(ServerPlayer p, int delay, String id, LivingEntity aim) {
		Scheduler.after(delay, () -> {
			if (!p.isAlive()) return;
			if (aim != null && aim.isAlive()) p.lookAt(EntityAnchorArgument.Anchor.EYES, aim.getEyePosition());
			Skill s = Skills.get(id);
			MagicData d = MagicState.get(p);
			d.light = d.maxLight();
			d.sap = d.maxSap();
			if (s.channelled()) {
				// a held skill: keep it held for almost four seconds, then let go
				float yaw0 = p.getYRot(), pitch0 = p.getXRot();
				Scheduler.repeat(0, 1, 75, t -> {
					// sweep the gaze left and right once the prey is held, so the hand is dragged around
					if (t > 40) p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), yaw0 + (float) Math.sin((t - 40) * 0.18) * 35f, pitch0);
					Net.pose(p, s.pose().ordinal(), 14, s.id());
					return s.channel().tick(p, d, d.power(s.path()), t);
				});
				return;
			}
			if (s.fn().cast(p, d, d.power(s.path())) && s.pose() != Pose.NONE) Net.pose(p, s.pose().ordinal(), s.poseTicks(), s.id());
		});
	}

	static void combo(ServerPlayer p, int delay) {
		for (int i = 0; i < 3; i++) Scheduler.after(delay + i * 17, () -> Paladin.swing(p));
	}

	public static void run(ServerPlayer p) {
		prepare(p);
		List<Mob> foes = foes(p.serverLevel(), p.position(), p.getYRot(), false);
		LivingEntity mid = foes.get(Math.min(2, foes.size() - 1));
		cast(p, 10, "light_leap", mid);
		cast(p, 70, "light_consecrate", mid);
		cast(p, 130, "light_throw", mid);
		cast(p, 200, "light_judgement", mid);
		cast(p, 270, "light_bastion", mid);
		cast(p, 360, "light_avatar", mid);
		combo(p, 400);
	}

	public static void m1(ServerPlayer p) {
		prepare(p);
		foes(p.serverLevel(), p.position(), p.getYRot(), true);
		combo(p, 10);
	}

	/** Gives the player the whole Nature path, full sap and the staff (druid scenes). */
	static void prepareNature(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.NATURE)) d.paths.add(PathType.NATURE);
		for (SkillNode n : Skills.of(PathType.NATURE)) d.unlocked.add(n.id());
		d.sap = d.maxSap();
		d.dirty = true;
		if (!p.getMainHandItem().is(ModItems.DRUID_STAFF)) com.maxi.paths.nature.Druid.giveStaff(p);
	}

	public static void show(ServerPlayer p, String what) {
		ServerLevel l = p.serverLevel();
		boolean nature = what.startsWith("nature");
		if (nature) prepareNature(p); else prepare(p);
		p.setGameMode(GameType.CREATIVE);
		p.getAbilities().flying = false;
		p.onUpdateAbilities();
		if (what.equals("cleanup")) { if (stage != null) platform(l, false); stage = null; return; }
		if (stage == null || what.equals("reset")) {
			if (stage != null) platform(l, false);
			stage = new Vec3(Math.floor(p.getX()) + 0.5, 200, Math.floor(p.getZ()) + 0.5);
			stageYaw = Math.round(p.getYRot() / 90f) * 90f;
			platform(l, true);
		}
		p.teleportTo(l, stage.x, stage.y, stage.z, stageYaw, 8f);
		for (HolyEntity h : l.getEntitiesOfClass(HolyEntity.class, p.getBoundingBox().inflate(60))) h.discard();
		for (var g : l.getEntitiesOfClass(com.maxi.paths.nature.GroveEntity.class, p.getBoundingBox().inflate(60))) g.discard();
		if (what.equals("reset")) return;
		boolean close = what.equals("m1") || what.equals("nature_grasshand") || what.equals("light_consecrate") || what.equals("light_bastion") || what.equals("light_avatar");
		List<Mob> foes = foes(l, stage, stageYaw, close);
		if (what.equals("nature_grasshand")) foes.forEach(m -> m.setNoAi(false)); // still mobs ignore being thrown
		LivingEntity mid = foes.get(Math.min(2, foes.size() - 1));
		if (what.equals("m1")) combo(p, 15);
		else if (what.equals("nature_m1")) for (int i = 0; i < 4; i++) { int k = i; Scheduler.after(15 + i * 12, () -> { p.lookAt(EntityAnchorArgument.Anchor.EYES, foes.get(k % foes.size()).getEyePosition()); com.maxi.paths.nature.Druid.shoot(p); }); }
		else if (Skills.get(what) != null) {
			cast(p, 15, what, mid);
			if (what.equals("light_avatar")) combo(p, 60);
			if (what.equals("light_aegis")) {
				// the foes loose arrows at you, so the shield has something to throw back
				Scheduler.repeat(25, 6, 14, i -> {
					Mob from = foes.get(i % foes.size());
					if (!from.isAlive() || !p.isAlive()) return true;
					var arrow = new net.minecraft.world.entity.projectile.Arrow(l, from, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
					Vec3 to = p.getEyePosition().subtract(from.getEyePosition());
					arrow.setPos(from.getEyePosition().add(to.normalize()));
					arrow.shoot(to.x, to.y + to.horizontalDistance() * 0.05, to.z, 1.8f, 0);
					l.addFreshEntity(arrow);
					return true;
				});
			}
		}
	}

	/** Five still husks in front (three right up close for melee), sturdy enough to survive a scene. */
	static List<Mob> foes(ServerLevel l, Vec3 o, float yawDeg, boolean close) {
		for (Mob m : l.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(o, o).inflate(48), x -> x instanceof Enemy)) m.discard();
		float yaw = yawDeg * ((float) Math.PI / 180f);
		Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), side = new Vec3(-fwd.z, 0, fwd.x);
		Vec3[] at = close
				? new Vec3[]{o.add(fwd.scale(2.6)).add(side.scale(-1)), o.add(fwd.scale(2.8)).add(side.scale(1)), o.add(fwd.scale(3.2))}
				: new Vec3[]{o.add(fwd.scale(8)).add(side.scale(-3)), o.add(fwd.scale(9)).add(side.scale(2)), o.add(fwd.scale(10)), o.add(fwd.scale(12)).add(side.scale(-2)), o.add(fwd.scale(12)).add(side.scale(3))};
		List<Mob> out = new ArrayList<>();
		for (Vec3 a : at) {
			Mob m = EntityType.HUSK.create(l);
			if (m == null) continue;
			BlockPos g = Targeting.ground(l, a.x, a.y + 2, a.z);
			m.moveTo(a.x, g == null ? a.y : g.getY() + 1, a.z, yawDeg + 180, 0);
			m.setPersistenceRequired();
			m.setNoAi(true);
			m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
			m.setHealth(400);
			l.addFreshEntity(m);
			out.add(m);
		}
		return out;
	}

	private static void platform(ServerLevel l, boolean place) {
		BlockPos c = BlockPos.containing(stage.x, stage.y - 1, stage.z);
		var state = place ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.AIR.defaultBlockState();
		for (BlockPos b : BlockPos.betweenClosed(c.offset(-22, 0, -22), c.offset(22, 0, 22))) l.setBlock(b, state, 2);
	}
}
