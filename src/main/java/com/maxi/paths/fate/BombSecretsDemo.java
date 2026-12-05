package com.maxi.paths.fate;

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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * Dev scenes of the Zuendung mastery, the scroll secrets and the hidden secrets (LightDemo, {@code /maxi demo show <name>}). Each
 * scene clears the stage's foes, any running loop, twin and marks, sets the hidden secrets it needs (only those) and places its own
 * foes (sturdy, still, AI kept unless said):
 * <ul>
 *   <li>{@code fate_loop}: the loop on the middle husk, a mark on the left one; you walk off, take hits, the right husk burns; 4.5 s later
 *   the second press throws everything back, then the mark and the anchor go off (survival for the scene, so the hearts show).</li>
 *   <li>{@code fate_loop_death}: the same, but a deadly blow instead of the second press: the death is cancelled and the loop closes.</li>
 *   <li>{@code fate_clock}: Totenuhr: the loop with two anchors (the second picked by itself), closed after 7 s.</li>
 *   <li>{@code fate_rain}: Bombenregen on a ring of five husks 10 blocks ahead.</li>
 *   <li>{@code fate_twin}: Zwillingslunte, then two marks (two main marks while the hands burn) that go off one after the other;
 *   each echoes as a spark arc to the husk nearest to you.</li>
 *   <li>{@code fate_secret}: Stille Zuendung is forgotten and awakens again (title, ring, sound).</li>
 *   <li>{@code fate_silent}: a mark goes off loud, then Stille Zuendung awakens and the next one is silent.</li>
 *   <li>{@code fate_creeper}: survival; two creepers close by ignore you; the one you mark walks to the husk 9 blocks ahead and goes off.</li>
 *   <li>{@code fate_heart}: survival at 3 hearts, heat at 100: the Grossbombe heals you.</li>
 *   <li>{@code fate_ember}: the heat floor (it stops at 30), then blasts that set the husks on fire.</li>
 *   <li>{@code fate_fuse}: survival; a husk next to you strikes twice (2.5 s apart) and explodes each time.</li>
 * </ul>
 */
public final class BombSecretsDemo {
	private BombSecretsDemo() {}

	private static final Set<String> IDS = Set.of("fate_loop", "fate_loop_death", "fate_clock", "fate_rain", "fate_twin", "fate_secret",
			"fate_silent", "fate_creeper", "fate_heart", "fate_ember", "fate_fuse");

	public static boolean handles(String what) { return IDS.contains(what); }

	/** stage: where the player stands, yaw: the way they face. */
	public static void run(ServerPlayer p, ServerLevel l, Vec3 stage, float yaw, String what) {
		for (Mob m : l.getEntitiesOfClass(Mob.class, new AABB(stage, stage).inflate(48), x -> x instanceof Enemy)) m.discard();
		BombLoop.clear(p);
		BombScrolls.endTwin(p.getUUID(), null);
		BombMarks.clear(p);
		MagicData d = MagicState.get(p);
		d.heat = 0;
		d.bigReady = false;
		d.dirty = true;
		switch (what) {
			case "fate_loop", "fate_loop_death", "fate_clock" -> {
				boolean clock = what.equals("fate_clock"), death = what.equals("fate_loop_death");
				secrets(p, clock ? "fate_clock" : null);
				Mob left = mob(l, stage, yaw, EntityType.HUSK, 7, -3, false);
				Mob mid = mob(l, stage, yaw, EntityType.HUSK, 8, 0, false);
				Mob right = mob(l, stage, yaw, EntityType.HUSK, 7, 3, false);
				p.setGameMode(GameType.SURVIVAL);
				Scheduler.after(15, () -> { look(p, mid.getEyePosition()); cast(p, "fate_loop"); });
				Scheduler.after(35, () -> { if (left.isAlive()) { look(p, left.getEyePosition()); FateSkills.touch(p, left, true); } });
				// what happens in the loop: you walk four blocks to the side, the right husk burns and is pushed, you are hurt
				Vec3 side = side(yaw);
				Scheduler.repeat(55, 1, 20, i -> { if (p.isAlive()) p.teleportTo(p.getX() + side.x * 0.2, p.getY(), p.getZ() + side.z * 0.2); return true; });
				Scheduler.after(70, () -> { right.setRemainingFireTicks(200); right.setDeltaMovement(fwd(yaw).scale(0.8).add(0, 0.4, 0)); right.hurtMarked = true; right.setHealth(120); });
				Scheduler.after(80, () -> { if (p.isAlive()) { p.invulnerableTime = 0; p.hurt(l.damageSources().magic(), 9f); } });
				if (death) Scheduler.after(110, () -> { if (p.isAlive()) { p.invulnerableTime = 0; p.hurt(l.damageSources().magic(), 1000f); } });
				else Scheduler.after(clock ? 150 : 110, () -> { look(p, mid.getEyePosition()); cast(p, "fate_loop"); });
				Scheduler.after(240, () -> { if (p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL) p.setGameMode(GameType.CREATIVE); p.setHealth(p.getMaxHealth()); });
			}
			case "fate_rain" -> {
				secrets(p, null);
				Vec3 c = ahead(stage, yaw, 10, 0);
				for (int i = 0; i < 5; i++) {
					double a = i * Math.PI * 2 / 5;
					mob(l, stage, yaw, EntityType.HUSK, 10 + Math.cos(a) * 3.5, Math.sin(a) * 3.5, false);
				}
				BlockPos g = Targeting.ground(l, c.x, c.y + 2, c.z);
				Vec3 spot = g == null ? c : new Vec3(c.x, g.getY() + 1, c.z);
				Scheduler.after(15, () -> { look(p, spot); cast(p, "fate_rain"); });
			}
			case "fate_twin" -> {
				secrets(p, null);
				Mob a = mob(l, stage, yaw, EntityType.HUSK, 6, -1.5, false);
				Mob b = mob(l, stage, yaw, EntityType.HUSK, 7, 2, false);
				mob(l, stage, yaw, EntityType.HUSK, 9, 6, false);
				mob(l, stage, yaw, EntityType.HUSK, 9, -6, false);
				Scheduler.after(15, () -> cast(p, "fate_twin"));
				Scheduler.after(45, () -> { if (a.isAlive()) { look(p, a.getEyePosition()); FateSkills.touch(p, a, true); } });
				Scheduler.after(65, () -> { if (b.isAlive()) { look(p, b.getEyePosition()); FateSkills.touch(p, b, true); } });
				Scheduler.after(95, () -> detonateOldest(p));
				Scheduler.after(130, () -> detonateOldest(p));
			}
			case "fate_secret" -> {
				d.unlocked.remove("fate_silent");
				d.dirty = true;
				MagicState.sync(p);
				Scheduler.after(20, () -> BombSecrets.awaken(p, "fate_silent"));
			}
			case "fate_silent" -> {
				secrets(p, null);
				Mob a = mob(l, stage, yaw, EntityType.HUSK, 6, -1.5, false);
				Mob b = mob(l, stage, yaw, EntityType.HUSK, 6, 1.5, false);
				Scheduler.after(15, () -> markAndBlow(p, a, 18));
				Scheduler.after(60, () -> BombSecrets.awaken(p, "fate_silent"));
				Scheduler.after(110, () -> markAndBlow(p, b, 18));
			}
			case "fate_creeper" -> {
				secrets(p, "fate_creeper");
				mob(l, stage, yaw, EntityType.HUSK, 9, 0, false);
				Mob c1 = mob(l, stage, yaw, EntityType.CREEPER, 4, -2.5, true);
				Mob c2 = mob(l, stage, yaw, EntityType.CREEPER, 4, 2.5, true);
				for (Mob c : new Mob[]{c1, c2}) { c.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20); c.setHealth(20); }
				p.setGameMode(GameType.SURVIVAL);
				Scheduler.after(40, () -> { if (c1.isAlive()) { look(p, c1.getEyePosition()); FateSkills.touch(p, c1, true); } });
				Scheduler.after(260, () -> {
					if (p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL) p.setGameMode(GameType.CREATIVE);
					for (Creeper c : l.getEntitiesOfClass(Creeper.class, new AABB(stage, stage).inflate(48))) c.discard();
				});
			}
			case "fate_heart" -> {
				secrets(p, "fate_heart");
				Mob a = mob(l, stage, yaw, EntityType.HUSK, 6, 0, false);
				p.setGameMode(GameType.SURVIVAL);
				p.setHealth(6f);
				Scheduler.after(15, () -> Fate.addHeat(p, 200f));
				Scheduler.after(40, () -> markAndBlow(p, a, 18));
				Scheduler.after(140, () -> { if (p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL) p.setGameMode(GameType.CREATIVE); });
			}
			case "fate_ember" -> {
				secrets(p, "fate_ember");
				Mob a = mob(l, stage, yaw, EntityType.HUSK, 6, -1.5, false);
				Mob b = mob(l, stage, yaw, EntityType.HUSK, 6.5, 1.5, false);
				Scheduler.after(30, () -> markAndBlow(p, a, 18));
				Scheduler.after(80, () -> { if (b.isAlive() && p.isAlive()) BombBlast.explode(p, l, b.position().add(0, b.getBbHeight() * 0.5, 0), (float) Fate.v("fate_small_radius"), (float) Fate.v("fate_small_damage"), BombBlast.Kind.SMALL, b, false); });
			}
			case "fate_fuse" -> {
				secrets(p, "fate_fuse");
				Mob h = mob(l, stage, yaw, EntityType.HUSK, 1.8, 0, true);
				p.setGameMode(GameType.SURVIVAL);
				Scheduler.after(20, () -> strike(p, h));
				Scheduler.after(70, () -> strike(p, h));
				Scheduler.after(140, () -> { if (p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL) p.setGameMode(GameType.CREATIVE); p.setHealth(p.getMaxHealth()); });
			}
			default -> {}
		}
	}

	/** Only these hidden secrets awake (null: none): the scenes show one at a time. */
	private static void secrets(ServerPlayer p, String keep) {
		MagicData d = MagicState.get(p);
		d.unlocked.removeAll(BombSecrets.IDS);
		if (keep != null) d.unlocked.add(keep);
		d.dirty = true;
		MagicState.sync(p);
	}

	/** You touch the body from afar (a main mark), then after ticks it goes off. */
	private static void markAndBlow(ServerPlayer p, Mob m, int ticks) {
		if (!p.isAlive() || !m.isAlive()) return;
		look(p, m.getEyePosition());
		BombMarks.Mark mk = FateSkills.touch(p, m, true);
		Scheduler.after(ticks, () -> { if (p.isAlive() && BombMarks.has(p, mk)) BombMarks.detonate(p, mk); });
	}

	private static void detonateOldest(ServerPlayer p) {
		var mains = BombMarks.mains(p);
		if (!mains.isEmpty() && p.isAlive()) BombMarks.detonate(p, mains.get(0));
	}

	/** A melee blow of the husk on you, the way a mob strikes. */
	private static void strike(ServerPlayer p, Mob h) {
		if (!p.isAlive() || !h.isAlive()) return;
		h.lookAt(EntityAnchorArgument.Anchor.EYES, p.getEyePosition());
		h.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
		p.invulnerableTime = 0;
		h.doHurtTarget(p);
	}

	/** The way a player casts it: full powder, no cooldown, cast, the pose. */
	private static void cast(ServerPlayer p, String id) {
		if (!p.isAlive()) return;
		Skill s = Skills.get(id);
		if (s == null) return;
		MagicData d = MagicState.get(p);
		d.powder = d.maxPowder();
		d.cooldowns.remove(id);
		d.dirty = true;
		if (s.fn().cast(p, d, d.power(s.path())) && s.pose() != Pose.NONE) Net.pose(p, s.pose().ordinal(), s.poseTicks(), s.id());
	}

	private static Vec3 fwd(float yawDeg) {
		double y = Math.toRadians(yawDeg);
		return new Vec3(-Math.sin(y), 0, Math.cos(y));
	}

	private static Vec3 side(float yawDeg) { Vec3 f = fwd(yawDeg); return new Vec3(-f.z, 0, f.x); }

	private static Vec3 ahead(Vec3 stage, float yaw, double a, double s) { return stage.add(fwd(yaw).scale(a)).add(side(yaw).scale(s)); }

	/** A sturdy foe (400 health; a creeper keeps its own); ai false: it stands still (speed 0) but keeps its AI. */
	private static Mob mob(ServerLevel l, Vec3 stage, float yaw, EntityType<? extends Mob> type, double ahead, double aside, boolean ai) {
		Vec3 a = ahead(stage, yaw, ahead, aside);
		Mob m = type.create(l);
		if (m == null) throw new IllegalStateException("no " + type);
		BlockPos g = Targeting.ground(l, a.x, a.y + 2, a.z);
		m.moveTo(a.x, g == null ? a.y : g.getY() + 1, a.z, yaw + 180, 0);
		m.setPersistenceRequired();
		if (!(m instanceof Creeper)) {
			m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
			m.setHealth(400);
		}
		if (!ai) m.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
		l.addFreshEntity(m);
		return m;
	}

	private static void look(ServerPlayer p, Vec3 at) { if (p.isAlive()) p.lookAt(EntityAnchorArgument.Anchor.EYES, at); }
}
