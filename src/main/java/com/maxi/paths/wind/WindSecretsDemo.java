package com.maxi.paths.wind;

import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.Pose;
import com.maxi.magic.Scheduler;
import com.maxi.magic.Skill;
import com.maxi.magic.Skills;
import com.maxi.magic.Targeting;
import com.maxi.net.Net;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * Dev scenes of the Task 4 wind skills (LightDemo, {@code /maxi demo show <name>}). The foes stand still (speed 0) but keep their AI,
 * so pushes and lifts move them.
 * <ul>
 *   <li>{@code wind_form}: you play it in survival (the flight is the skill's): the body turns to wind, you rise and fly, three combo
 *       blows on husks close in front (each leaves a small tornado), then two husks shoot arrows that fly through you. Back to creative
 *       when it is over.</li>
 *   <li>{@code wind_spirit}: three husks 8-12 blocks ahead; the spirit throws its sickles at them.</li>
 *   <li>{@code wind_vacuum}: a vindicator (chokes) on fire with a husk beside it (undead: only held), fire on the floor round them, an
 *       archer behind them whose arrows drop inside the sphere.</li>
 *   <li>{@code wind_sonic}: momentum to 100, the clap at a husk row (one outside the cone); 3 s later a second clap without momentum
 *       (it fails).</li>
 *   <li>{@code wind_crown}: the cloud, then two rounds of three combo blows on husks close in front (each struck by lightning).</li>
 *   <li>{@code wind_secret}: Schallbruch is forgotten and awakens again (title, ring, sound).</li>
 * </ul>
 * The combo blows go through WindSkills.palm: the small tornados and the lightning need the combo hook (WindForm.onComboHit) in it.
 */
public final class WindSecretsDemo {
	private WindSecretsDemo() {}

	private static final Set<String> IDS = Set.of("wind_form", "wind_spirit", "wind_vacuum", "wind_sonic", "wind_crown", "wind_secret");

	public static boolean handles(String what) { return IDS.contains(what); }

	/** stage: where the player stands, yaw: the way they face. */
	public static void run(ServerPlayer p, ServerLevel l, Vec3 stage, float yaw, String what) {
		for (Mob m : l.getEntitiesOfClass(Mob.class, new AABB(stage, stage).inflate(48), x -> x instanceof Enemy)) m.discard();
		for (Arrow a : l.getEntitiesOfClass(Arrow.class, new AABB(stage, stage).inflate(48))) a.discard();
		WindForm.stop(p);
		WindStorm.stopCrown(p);
		WindSpirit.removeAll(p);
		Vec3 f = fwd(yaw);
		switch (what) {
			case "wind_form" -> {
				List<Mob> close = List.of(mob(l, stage, yaw, EntityType.HUSK, 2.6, -1), mob(l, stage, yaw, EntityType.HUSK, 3.2, 0), mob(l, stage, yaw, EntityType.HUSK, 2.8, 1));
				List<Mob> archers = List.of(mob(l, stage, yaw, EntityType.HUSK, 10, -3), mob(l, stage, yaw, EntityType.HUSK, 10, 3));
				p.setGameMode(GameType.SURVIVAL);
				Scheduler.after(15, () -> cast(p, "wind_form"));
				// rise on the wind
				Scheduler.after(40, () -> { if (WindForm.active(p)) { p.getAbilities().flying = true; p.onUpdateAbilities(); p.teleportTo(p.getX(), p.getY() + 1.2, p.getZ()); } });
				combo(p, close, 60);
				Scheduler.repeat(110, 6, 8, i -> { Mob a = archers.get(i % 2); if (a.isAlive() && p.isAlive()) arrow(l, a, p.getBoundingBox().getCenter()); return true; });
				combo(p, close, 170);
				Scheduler.after(15 + (int) Wind.v("wind_form_ticks") + 40, () -> { if (p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL) p.setGameMode(GameType.CREATIVE); });
			}
			case "wind_spirit" -> {
				Mob mid = mob(l, stage, yaw, EntityType.HUSK, 10, 2);
				mob(l, stage, yaw, EntityType.HUSK, 8, -3);
				mob(l, stage, yaw, EntityType.HUSK, 12, 0);
				Scheduler.after(15, () -> { look(p, mid.getEyePosition()); cast(p, "wind_spirit"); });
			}
			case "wind_vacuum" -> {
				Mob target = mob(l, stage, yaw, EntityType.VINDICATOR, 8, 0);
				mob(l, stage, yaw, EntityType.HUSK, 8.5, 1.8);
				Mob archer = mob(l, stage, yaw, EntityType.HUSK, 15, 0.5);
				target.setRemainingFireTicks(400);
				for (double[] at : new double[][]{{7, -1.5}, {9, -1}, {7.5, 2.8}}) {
					Vec3 a = stage.add(f.scale(at[0])).add(side(yaw).scale(at[1]));
					BlockPos g = Targeting.ground(l, a.x, a.y + 2, a.z);
					if (g != null) l.setBlockAndUpdate(g.above(), Blocks.FIRE.defaultBlockState());
				}
				Scheduler.after(15, () -> { look(p, target.getEyePosition()); Net.pose(p, Pose.PUSH.ordinal(), 100, "wind_vacuum"); WindVacuum.demo(p, 100); });
				Scheduler.repeat(40, 8, 5, i -> { if (archer.isAlive()) arrow(l, archer, p.getBoundingBox().getCenter()); return true; });
			}
			case "wind_sonic" -> {
				Mob mid = mob(l, stage, yaw, EntityType.HUSK, 9, 1);
				mob(l, stage, yaw, EntityType.HUSK, 6, -1);
				mob(l, stage, yaw, EntityType.HUSK, 12, 0);
				mob(l, stage, yaw, EntityType.HUSK, 7, 6); // outside the cone: stays
				Scheduler.after(10, () -> { MagicData d = MagicState.get(p); d.momentum = d.maxMomentum(); d.stormReady = true; d.dirty = true; });
				Scheduler.after(15, () -> { MagicData d = MagicState.get(p); d.momentum = d.maxMomentum(); d.dirty = true; look(p, mid.getEyePosition()); cast(p, "wind_sonic"); });
				Scheduler.after(75, () -> cast(p, "wind_sonic")); // no momentum left: it fails
			}
			case "wind_crown" -> {
				List<Mob> close = List.of(mob(l, stage, yaw, EntityType.HUSK, 2.6, -1), mob(l, stage, yaw, EntityType.HUSK, 3.2, 0), mob(l, stage, yaw, EntityType.HUSK, 2.8, 1));
				Scheduler.after(15, () -> cast(p, "wind_crown"));
				combo(p, close, 45);
				combo(p, close, 100);
			}
			case "wind_secret" -> {
				MagicData d = MagicState.get(p);
				d.unlocked.remove("wind_sonic");
				for (int i = 0; i < d.bar.length; i++) if ("wind_sonic".equals(d.bar[i])) d.bar[i] = null;
				d.dirty = true;
				MagicState.sync(p);
				Scheduler.after(20, () -> WindSecrets.awaken(p, "wind_sonic"));
			}
			default -> {}
		}
	}

	/** Three combo blows at the foes in front (through WindSkills.palm, the way the left click strikes). */
	private static void combo(ServerPlayer p, List<Mob> foes, int at) {
		for (int i = 0; i < 3; i++) {
			int k = i;
			Scheduler.after(at + i * 10, () -> {
				if (!p.isAlive()) return;
				Mob m = foes.get(k % foes.size());
				if (m.isAlive()) look(p, m.getEyePosition());
				WindSkills.palm(p);
			});
		}
	}

	/** The way a player casts it: full breath, no cooldown, cast, the pose. */
	private static void cast(ServerPlayer p, String id) {
		if (!p.isAlive()) return;
		Skill s = Skills.get(id);
		MagicData d = MagicState.get(p);
		d.breath = d.maxBreath();
		d.cooldowns.remove(id);
		d.dirty = true;
		if (s.fn().cast(p, d, d.power(s.path())) && s.pose() != Pose.NONE) Net.pose(p, s.pose().ordinal(), s.poseTicks(), s.id());
	}

	private static Vec3 fwd(float yawDeg) {
		double y = Math.toRadians(yawDeg);
		return new Vec3(-Math.sin(y), 0, Math.cos(y));
	}

	private static Vec3 side(float yawDeg) { Vec3 f = fwd(yawDeg); return new Vec3(-f.z, 0, f.x); }

	/** A sturdy foe that stands still (speed 0) but keeps its AI, so it can be pushed and lifted. */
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

	private static void arrow(ServerLevel l, LivingEntity from, Vec3 to) {
		Arrow a = new Arrow(l, from, new ItemStack(Items.ARROW), null);
		Vec3 d = to.subtract(from.getEyePosition());
		a.setPos(from.getEyePosition().add(d.normalize().scale(0.8)));
		a.shoot(d.x, d.y + d.horizontalDistance() * 0.04, d.z, 1.8f, 0);
		l.addFreshEntity(a);
		l.playSound(null, from.blockPosition(), SoundEvents.SKELETON_SHOOT, SoundSource.HOSTILE, 1f, 1f);
	}
}
