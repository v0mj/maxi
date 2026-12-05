package com.maxi.paths.fate;

import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.Pose;
import com.maxi.magic.Scheduler;
import com.maxi.magic.Skill;
import com.maxi.magic.Skills;
import com.maxi.magic.Targeting;
import com.maxi.net.Net;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * Dev scenes of the Task 2 Zuendung actives (LightDemo, {@code /maxi demo show <id>}); {@code <id>_big} fills the heat to 100
 * first, so the first blast of the scene is a Grossbombe. The foes stand still (speed 0) but keep their AI, so blasts push them.
 * <ul>
 *   <li>{@code fate_blast}: three husks 8-9 blocks ahead, Knall on the middle one, then on the left one (_big: the first is the
 *   Grossbombe).</li>
 *   <li>{@code fate_combo}: three husks close in front, the three blows; the third leaves a mark, which Erste Bombe then sets off.</li>
 *   <li>{@code fate_bomb}: you mark the middle husk, then the bomb is set off (looking up at nothing).</li>
 *   <li>{@code fate_seeker}: three husks 8-11 blocks ahead, the right one burning: the beetle runs to it first, then the others.</li>
 *   <li>{@code fate_bubbles}: four husks in a fan 6-9 blocks ahead, the bubbles drift out and home in.</li>
 *   <li>{@code fate_jump}: three husks round you, the blast throws you up and forward.</li>
 *   <li>{@code fate_chain}: a pack of four husks 6 blocks ahead, one marked; Kettenzuendung: its blast, the pack pops after.</li>
 *   <li>{@code fate_coin}: three husks close together 9 blocks ahead, the coin bursts into shrapnel on the middle one.</li>
 *   <li>{@code fate_punchmark}: three husks close in front, one punch each: every punch marks (the first mark fizzles when the third
 *   comes, two may be held), then Erste Bombe sets the two off.</li>
 *   <li>{@code fate_itembomb}: you sneak and drop a gold ingot (Q): an item bomb; a husk 9 blocks ahead picks it up and carries the bomb, then you set it off.</li>
 * </ul>
 */
public final class FateSkillDemo {
	private FateSkillDemo() {}

	private static final Set<String> SKILLS = Set.of("fate_blast", "fate_combo", "fate_bomb", "fate_seeker", "fate_bubbles", "fate_jump", "fate_chain", "fate_coin",
			"fate_punchmark", "fate_itembomb");

	public static boolean handles(String what) {
		return SKILLS.contains(what) || (what.endsWith("_big") && SKILLS.contains(what.substring(0, what.length() - 4)));
	}

	public static void run(ServerPlayer p, ServerLevel l, Vec3 stage, float yaw, String what) {
		boolean big = what.endsWith("_big");
		String id = big ? what.substring(0, what.length() - 4) : what;
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.FATE)) { p.sendSystemMessage(Component.literal(what + ": first /maxi path fate")); return; }
		for (Mob m : l.getEntitiesOfClass(Mob.class, new AABB(stage, stage).inflate(48), x -> x instanceof Enemy)) m.discard();
		for (var e : l.getEntitiesOfClass(SeekerBomb.class, new AABB(stage, stage).inflate(48))) e.discard();
		for (var e : l.getEntitiesOfClass(BubbleBomb.class, new AABB(stage, stage).inflate(48))) e.discard();
		BombMarks.clear(p);
		d.heat = 0;
		d.bigReady = false;
		d.dirty = true;
		if (big) Scheduler.after(8, () -> { if (p.isAlive()) Fate.addHeat(p, 1000f); }); // the fuse hiss, the ring glows
		int t0 = big ? 30 : 15;
		Vec3 f = fwd(yaw), s = side(yaw);
		switch (id) {
			case "fate_blast" -> {
				Mob mid = mob(l, stage, yaw, EntityType.HUSK, 8, 0);
				Mob left = mob(l, stage, yaw, EntityType.HUSK, 9, -2.5);
				mob(l, stage, yaw, EntityType.HUSK, 9, 2.5);
				Scheduler.after(t0, () -> { look(p, mid.getEyePosition()); cast(p, "fate_blast"); });
				Scheduler.after(t0 + 30, () -> { if (left.isAlive()) { look(p, left.getEyePosition()); cast(p, "fate_blast"); } });
			}
			case "fate_combo" -> {
				List<Mob> foes = List.of(mob(l, stage, yaw, EntityType.HUSK, 2.6, -1), mob(l, stage, yaw, EntityType.HUSK, 3.0, 0), mob(l, stage, yaw, EntityType.HUSK, 2.8, 1));
				for (int i = 0; i < 3; i++) Scheduler.after(t0 + i * 12, () -> { if (p.isAlive()) { look(p, foes.get(1).getEyePosition()); FateSkills.combo(p, true); } });
				// the mark of the third blow goes off (looking up: nothing new in sight)
				Scheduler.after(t0 + 50, () -> { look(p, p.getEyePosition().add(f.scale(3)).add(0, 8, 0)); cast(p, "fate_bomb"); });
			}
			case "fate_bomb" -> {
				Mob mid = mob(l, stage, yaw, EntityType.HUSK, 4.5, 0);
				mob(l, stage, yaw, EntityType.HUSK, 5.5, -1.6);
				mob(l, stage, yaw, EntityType.HUSK, 5.5, 1.6);
				Scheduler.after(t0, () -> { look(p, mid.getEyePosition()); cast(p, "fate_bomb"); });
				Scheduler.after(t0 + 35, () -> { look(p, p.getEyePosition().add(f.scale(3)).add(0, 8, 0)); cast(p, "fate_bomb"); });
			}
			case "fate_seeker" -> {
				mob(l, stage, yaw, EntityType.HUSK, 8, -3);
				mob(l, stage, yaw, EntityType.HUSK, 11, 0);
				Mob hot = mob(l, stage, yaw, EntityType.HUSK, 9, 3);
				hot.setRemainingFireTicks(400);
				Scheduler.after(t0, () -> { look(p, p.getEyePosition().add(f.scale(6)).add(0, -1.5, 0)); cast(p, "fate_seeker"); });
			}
			case "fate_bubbles" -> {
				mob(l, stage, yaw, EntityType.HUSK, 6, -2.5);
				mob(l, stage, yaw, EntityType.HUSK, 7.5, -0.8);
				mob(l, stage, yaw, EntityType.HUSK, 8, 1.2);
				mob(l, stage, yaw, EntityType.HUSK, 9, 3);
				Scheduler.after(t0, () -> { look(p, p.getEyePosition().add(f.scale(8)).add(0, -0.5, 0)); cast(p, "fate_bubbles"); });
			}
			case "fate_jump" -> {
				mob(l, stage, yaw, EntityType.HUSK, 1.6, -0.8);
				mob(l, stage, yaw, EntityType.HUSK, 1.2, 1.2);
				mob(l, stage, yaw, EntityType.HUSK, -1.4, 0.4);
				Scheduler.after(t0, () -> { look(p, p.getEyePosition().add(f.scale(6)).add(0, 1, 0)); cast(p, "fate_jump"); });
			}
			case "fate_chain" -> {
				Mob marked = mob(l, stage, yaw, EntityType.HUSK, 6, 0);
				mob(l, stage, yaw, EntityType.HUSK, 7, -1.5);
				mob(l, stage, yaw, EntityType.HUSK, 7, 1.5);
				mob(l, stage, yaw, EntityType.HUSK, 8.5, 0.4);
				Scheduler.after(t0, () -> { look(p, marked.getEyePosition()); cast(p, "fate_bomb"); });
				Scheduler.after(t0 + 30, () -> { look(p, marked.getEyePosition().add(0, 1, 0)); cast(p, "fate_chain"); });
			}
			case "fate_coin" -> {
				Mob mid = mob(l, stage, yaw, EntityType.HUSK, 9, 0);
				mob(l, stage, yaw, EntityType.HUSK, 9.6, -1.4);
				mob(l, stage, yaw, EntityType.HUSK, 9.6, 1.4);
				Scheduler.after(t0, () -> { look(p, mid.getEyePosition()); cast(p, "fate_coin"); });
				// _big: the coin itself makes no blast; a mark on the pack goes off in the cloud (the Grossbombe)
				if (big) {
					Scheduler.after(t0 + 2, () -> { if (p.isAlive() && mid.isAlive()) BombMarks.mark(p, mid, false); });
					Scheduler.after(t0 + 25, () -> { look(p, p.getEyePosition().add(f.scale(3)).add(0, 8, 0)); cast(p, "fate_bomb"); });
				}
			}
			case "fate_punchmark" -> {
				List<Mob> foes = List.of(mob(l, stage, yaw, EntityType.HUSK, 2.6, -1.3), mob(l, stage, yaw, EntityType.HUSK, 2.9, 0.1), mob(l, stage, yaw, EntityType.HUSK, 2.6, 1.5));
				for (int i = 0; i < 3; i++) {
					Mob m = foes.get(i);
					Scheduler.after(t0 + i * 14, () -> { if (p.isAlive() && m.isAlive()) { look(p, m.getEyePosition()); p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true); p.attack(m); BombMarks.punch(p, m); } });
				}
				// a plain M1 punch each (vanilla attack + the mark the attack event sets in play); then nothing new in sight: the held marks go off
				Scheduler.after(t0 + 60, () -> { look(p, p.getEyePosition().add(f.scale(3)).add(0, 8, 0)); cast(p, "fate_bomb"); });
			}
			case "fate_itembomb" -> {
				Mob walker = mob(l, stage, yaw, EntityType.HUSK, 9, 0.4);
				walker.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.23);
				Scheduler.after(t0, () -> {
					if (!p.isAlive()) return;
					look(p, p.getEyePosition().add(f.scale(3)).add(0, -1.4, 0));
					p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT));
					p.setShiftKeyDown(true);
					p.drop(false); // the real Q: BombDropMixin makes it a bomb
					p.setShiftKeyDown(false);
					// it lands 3 blocks ahead, out of the owner's own reach (the owner picking it up would just take the mark off)
					var mains = BombMarks.mains(p);
					if (!mains.isEmpty() && mains.get(mains.size() - 1).entity(l) instanceof ItemEntity it) {
						it.setPos(p.getX() + f.x * 3, p.getY(), p.getZ() + f.z * 3);
						it.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
						it.setPickUpDelay(10);
					}
				});
				// the husk picks the ingot up: it carries the bomb now (the pixel bomb moves over its head) and walks on with it
				walker.setCanPickUpLoot(true);
				Scheduler.repeat(t0 + 15, 10, 14, i -> {
					var mains = BombMarks.mains(p);
					if (!walker.isAlive() || mains.isEmpty() || !(mains.get(mains.size() - 1).entity(l) instanceof ItemEntity it)) return false;
					walker.getNavigation().moveTo(it.getX(), it.getY(), it.getZ(), 1.0);
					return true;
				});
				// later: the bomb goes off on the carrier (nothing new in sight: Erste Bombe sets it off)
				Scheduler.after(t0 + 85, () -> { if (p.isAlive()) { look(p, p.getEyePosition().add(f.scale(3)).add(0, 8, 0)); cast(p, "fate_bomb"); } });
			}
			default -> {}
		}
	}

	private static Vec3 fwd(float yawDeg) {
		double y = Math.toRadians(yawDeg);
		return new Vec3(-Math.sin(y), 0, Math.cos(y));
	}

	private static Vec3 side(float yawDeg) { Vec3 f = fwd(yawDeg); return new Vec3(-f.z, 0, f.x); }

	/** A sturdy husk that stands still (speed 0) but keeps its AI, so blasts push it. */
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

	private static void look(ServerPlayer p, Vec3 at) { if (p.isAlive()) p.lookAt(EntityAnchorArgument.Anchor.EYES, at); }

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
}
