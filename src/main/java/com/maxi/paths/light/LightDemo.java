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
		emptyHand(p);
	}

	/** Path weapons are drawn only for an empty-handed attack: put whatever is in hand into the inventory. */
	static void emptyHand(ServerPlayer p) {
		var held = p.getMainHandItem();
		if (held.isEmpty()) return;
		var copy = held.copy();
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
		if (!p.getInventory().add(copy)) p.drop(copy, false);
	}

	static void cast(ServerPlayer p, int delay, String id, LivingEntity aim) {
		Scheduler.after(delay, () -> {
			if (!p.isAlive()) return;
			if (aim != null && aim.isAlive()) p.lookAt(EntityAnchorArgument.Anchor.EYES, aim.getEyePosition());
			Skill s = Skills.get(id);
			MagicData d = MagicState.get(p);
			d.light = d.maxLight();
			d.sap = d.maxSap();
			d.blood = d.maxBlood();
			if (s.channelled()) {
				// a held skill: keep it held for almost four seconds, then let go
				Scheduler.repeat(0, 1, 75, t -> {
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
		emptyHand(p);
	}

	/** Gives the player the whole Blood path, full blood and the scythe (vampire scenes). */
	static void prepareBlood(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.BLOOD)) d.paths.add(PathType.BLOOD);
		for (SkillNode n : Skills.of(PathType.BLOOD)) d.unlocked.add(n.id());
		d.blood = d.maxBlood();
		d.dirty = true;
		emptyHand(p);
	}

	/** Gives the player the whole Bone path and full essence. */
	static void prepareBone(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.BONE)) d.paths.add(PathType.BONE);
		for (SkillNode n : Skills.of(PathType.BONE)) d.unlocked.add(n.id());
		d.essence = d.maxEssence();
		d.dirty = true;
		emptyHand(p);
	}

	static void boneCombo(ServerPlayer p, int delay, int rounds) {
		for (int i = 0; i < 3 * rounds; i++) Scheduler.after(delay + i * 14, () -> com.maxi.paths.bone.Ossuary.throwSpears(p, 0));
	}

	static void bloodCombo(ServerPlayer p, int delay, int rounds) {
		for (int i = 0; i < 3 * rounds; i++) Scheduler.after(delay + i * 15, () -> com.maxi.paths.blood.Vampire.swing(p));
	}

	/**
	 * Skeletal overgrowth, measured: the same hits (magic, a player's melee, an arrow, fall) on the victim (the player named
	 * Victim, else a husk 4 blocks ahead) before, while overgrown and after it has broken away; the health lost by each is
	 * written to the chat and the log. Overgrowth for 6 s here.
	 */
	static void overgrowthDamageTest(ServerPlayer p, ServerLevel l) {
		LivingEntity v = l.players().stream().filter(o -> o != p && o.getGameProfile().getName().equals("Victim")).findFirst().orElse(null);
		if (v == null) {
			Vec3 at = p.position().add(com.maxi.magic.Targeting.flat(p.getLookAngle()).normalize().scale(4));
			Mob m = EntityType.HUSK.create(l);
			m.moveTo(at.x, at.y, at.z, p.getYRot() + 180, 0);
			m.setNoAi(true);
			m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
			l.addFreshEntity(m);
			v = m;
		} else ((ServerPlayer) v).setGameMode(GameType.SURVIVAL);
		LivingEntity t = v;
		java.util.function.Consumer<String> round = when -> {
			StringBuilder sb = new StringBuilder("overgrowth dmg " + when + ":");
			Object[][] hits = {{"magic", l.damageSources().magic()}, {"melee", l.damageSources().playerAttack(p)},
					{"arrow", l.damageSources().arrow(null, p)}, {"fall", l.damageSources().fall()}};
			for (Object[] h : hits) {
				t.removeAllEffects();
				t.setHealth(t.getMaxHealth());
				t.invulnerableTime = 0;
				float before = t.getHealth();
				t.hurt((net.minecraft.world.damagesource.DamageSource) h[1], 10f);
				sb.append(' ').append(h[0]).append('=').append(String.format(java.util.Locale.ROOT, "%.2f", before - t.getHealth()));
			}
			t.setHealth(t.getMaxHealth());
			t.invulnerableTime = 0;
			com.maxi.Maxi.LOG.info(sb.toString());
			p.sendSystemMessage(net.minecraft.network.chat.Component.literal(sb.toString()));
		};
		Scheduler.after(5, () -> round.accept("before"));
		Scheduler.after(10, () -> com.maxi.paths.bone.BoneOvergrowthEntity.debugStart(l, p, t, 120));
		Scheduler.after(10 + com.maxi.paths.bone.BoneOvergrowthEntity.FORMED + 20, () -> round.accept("overgrown"));
		Scheduler.after(10 + com.maxi.paths.bone.BoneOvergrowthEntity.FORMED + 120 + com.maxi.paths.bone.BoneOvergrowthEntity.SHED + 10, () -> {
			round.accept("after (overgrown=" + com.maxi.paths.bone.BoneOvergrowthEntity.overgrown(t) + ")");
			if (t instanceof Mob) t.discard();
		});
	}

	public static void show(ServerPlayer p, String what) {
		// how a player whose skeleton was ripped out sees the screen
		if (what.equals("ripped")) { net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new Net.RippedS2C(100)); return; }
		ServerLevel l = p.serverLevel();
		boolean nature = what.startsWith("nature"), blood = what.startsWith("blood"), bone = what.startsWith("bone");
		if (what.equals("reset") || what.equals("cleanup") || what.startsWith("pose_")) { /* keep the weapon in hand */ }
		else if (nature) prepareNature(p); else if (blood) prepareBlood(p); else if (bone) prepareBone(p); else prepare(p);
		p.setGameMode(GameType.CREATIVE);
		p.getAbilities().flying = false;
		p.onUpdateAbilities();
		if (what.equals("cleanup")) { if (stage != null) platform(l, false); stage = null; return; }
		// pose_<name>: hold a player animation for 3 s on the spot (for checking a pose on a still frame)
		if (what.startsWith("pose_")) { Net.pose(p, Pose.SELF.ordinal(), 80, what.substring(5)); return; }
		if (stage == null || what.equals("reset")) {
			if (stage != null) platform(l, false);
			stage = new Vec3(Math.floor(p.getX()) + 0.5, 200, Math.floor(p.getZ()) + 0.5);
			stageYaw = Math.round(p.getYRot() / 90f) * 90f;
			platform(l, true);
		}
		p.teleportTo(l, stage.x, stage.y, stage.z, stageYaw, 8f);
		for (HolyEntity h : l.getEntitiesOfClass(HolyEntity.class, p.getBoundingBox().inflate(60))) h.discard();
		for (var g : l.getEntitiesOfClass(com.maxi.paths.nature.GroveEntity.class, p.getBoundingBox().inflate(60))) g.discard();
		for (var g : l.getEntitiesOfClass(com.maxi.paths.blood.NightEntity.class, p.getBoundingBox().inflate(60))) g.discard();
		for (var g : l.getEntitiesOfClass(com.maxi.paths.bone.BoneEntity.class, p.getBoundingBox().inflate(60))) g.discard();
		if (what.equals("reset")) return;
		if (what.equals("bone_armor_dmg")) { overgrowthDamageTest(p, l); return; }
		if (what.equals("bone_storm_pvp") || what.equals("bone_armor_pvp")) {
			// skeleton rip on the other player online (two-client test): they stand 5 blocks ahead on the stage, facing you
			// the victim: a player named Victim if there is one (two-client tests), else the first other one
			ServerPlayer v = l.players().stream().filter(o -> o != p && o.getGameProfile().getName().equals("Victim")).findFirst()
					.orElse(l.players().stream().filter(o -> o != p).findFirst().orElse(null));
			if (v == null) { p.sendSystemMessage(net.minecraft.network.chat.Component.literal("bone_storm_pvp: no second player online")); return; }
			// foes left from other demos would stand in the way
			for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40))) m.discard();
			float yaw = stageYaw * net.minecraft.util.Mth.DEG_TO_RAD;
			Vec3 at = stage.add(-net.minecraft.util.Mth.sin(yaw) * 5, 0, net.minecraft.util.Mth.cos(yaw) * 5);
			v.setGameMode(GameType.SURVIVAL);
			v.teleportTo(l, at.x, at.y, at.z, stageYaw + 180, 0);
			v.setHealth(v.getMaxHealth());
			v.removeAllEffects();
			// anyone else online watches from the side (spectating), level with the space between the two
			Vec3 mid = stage.add(at).scale(0.5), side = new Vec3(net.minecraft.util.Mth.cos(yaw), 0, net.minecraft.util.Mth.sin(yaw));
			for (ServerPlayer o : l.players()) if (o != p && o != v) {
				Vec3 w = mid.add(side.scale(5.5)).add(0, 0.6, 0);
				Vec3 look = mid.add(0, 1, 0).subtract(w);
				o.setGameMode(GameType.SPECTATOR);
				o.teleportTo(l, w.x, w.y, w.z, (float) (Math.atan2(-look.x, look.z) * 180 / Math.PI), (float) -(Math.atan2(look.y, look.horizontalDistance()) * 180 / Math.PI));
			}
			cast(p, 20, what.substring(0, what.length() - 4), v);
			return;
		}
		if (what.equals("shadow_event_horizon")) {
			MagicData d = MagicState.get(p);
			if (!d.has(PathType.SHADOW)) d.paths.add(PathType.SHADOW);
			for (SkillNode n : Skills.of(PathType.SHADOW)) d.unlocked.add(n.id());
			d.umbra = d.maxUmbra();
			d.cooldowns.remove("shadow_event_horizon");
			d.bar[0] = "shadow_event_horizon";
			d.dirty = true;
			emptyHand(p);
			// something to swallow: a patch of earth in front
			float yaw = stageYaw * net.minecraft.util.Mth.DEG_TO_RAD;
			net.minecraft.world.phys.Vec3 fwd = new net.minecraft.world.phys.Vec3(-net.minecraft.util.Mth.sin(yaw), 0, net.minecraft.util.Mth.cos(yaw));
			net.minecraft.core.BlockPos c = net.minecraft.core.BlockPos.containing(stage.add(fwd.scale(2.5)).subtract(0, 1, 0));
			for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
				l.setBlock(c.offset(dx, 0, dz), (dx + dz) % 3 == 0 ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState() : net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
			}
			Scheduler.after(10, () -> com.maxi.magic.MagicServer.startChannel(p, 0));
			Scheduler.after(10 + 9 * 20, () -> com.maxi.magic.MagicServer.stopChannel(p));
			return;
		}
		if (what.equals("shadow_step")) {
			// the Shadow path, full umbra, then the step straight ahead along the stage
			MagicData d = MagicState.get(p);
			if (!d.has(PathType.SHADOW)) d.paths.add(PathType.SHADOW);
			for (SkillNode n : Skills.of(PathType.SHADOW)) d.unlocked.add(n.id());
			d.umbra = d.maxUmbra();
			d.cooldowns.remove("shadow_step");
			d.dirty = true;
			emptyHand(p);
			cast(p, 10, "shadow_step", null);
			return;
		}
		boolean close = what.equals("m1") || what.equals("nature_rebirth") || what.equals("light_consecrate") || what.equals("light_bastion") || what.equals("light_avatar")
				|| what.equals("blood_m1") || what.equals("bone_m1") || what.equals("bone_armor") || what.equals("bone_sovereign") || what.equals("blood_moon") || what.equals("blood_cloak") || what.equals("blood_lord");
		List<Mob> foes = foes(l, stage, stageYaw, close, blood ? EntityType.VINDICATOR : EntityType.HUSK);
		if (what.equals("nature_rebirth")) {
			// lethal damage a second after the seed is laid: the cocoon (and its cutscene) should catch it
			Scheduler.after(40, () -> { p.setGameMode(GameType.SURVIVAL); p.hurt(l.damageSources().magic(), 1000f); });
			Scheduler.after(150, () -> p.setGameMode(GameType.CREATIVE));
		}
		LivingEntity mid = foes.get(Math.min(2, foes.size() - 1));
		// mobs without AI ignore being pushed: the chains must be able to drag them
		if (what.equals("blood_chains")) for (Mob m : foes) m.setNoAi(false);
		if (what.equals("m1")) combo(p, 15);
		else if (what.equals("blood_m1")) bloodCombo(p, 25, 2);
		else if (what.equals("bone_m1")) boneCombo(p, 20, 2);
		else if (what.equals("nature_m1")) for (int i = 0; i < 4; i++) { int k = i; Scheduler.after(15 + i * 12, () -> { p.lookAt(EntityAnchorArgument.Anchor.EYES, foes.get(k % foes.size()).getEyePosition()); com.maxi.paths.nature.Druid.shoot(p); }); }
		else if (Skills.get(what) != null) {
			cast(p, blood ? 25 : 15, what, mid);
			if (what.equals("light_avatar")) combo(p, 60);
			if (what.equals("blood_moon")) bloodCombo(p, 70, 1);
			if (what.equals("bone_sovereign")) boneCombo(p, 50, 2);
			if (what.equals("blood_lord")) {
				// rise on the new wings and strike from the air
				Scheduler.after(40, () -> { p.getAbilities().flying = true; p.onUpdateAbilities(); p.teleportTo(p.getX(), p.getY() + 1.6, p.getZ()); });
				bloodCombo(p, 70, 1);
			}
			if (what.equals("blood_cloak")) bloodCombo(p, 75, 1);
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
	static List<Mob> foes(ServerLevel l, Vec3 o, float yawDeg, boolean close) { return foes(l, o, yawDeg, close, EntityType.HUSK); }

	static List<Mob> foes(ServerLevel l, Vec3 o, float yawDeg, boolean close, EntityType<? extends Mob> type) {
		for (Mob m : l.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(o, o).inflate(48), x -> x instanceof Enemy)) m.discard();
		float yaw = yawDeg * ((float) Math.PI / 180f);
		Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), side = new Vec3(-fwd.z, 0, fwd.x);
		Vec3[] at = close
				? new Vec3[]{o.add(fwd.scale(2.6)).add(side.scale(-1)), o.add(fwd.scale(2.8)).add(side.scale(1)), o.add(fwd.scale(3.2))}
				: new Vec3[]{o.add(fwd.scale(8)).add(side.scale(-3)), o.add(fwd.scale(9)).add(side.scale(2)), o.add(fwd.scale(10)), o.add(fwd.scale(12)).add(side.scale(-2)), o.add(fwd.scale(12)).add(side.scale(3))};
		List<Mob> out = new ArrayList<>();
		for (Vec3 a : at) {
			Mob m = type.create(l);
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
