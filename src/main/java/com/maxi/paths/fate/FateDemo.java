package com.maxi.paths.fate;

import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.Scheduler;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * Dev demos of the Zuendung path on the /maxi demo show stage (LightDemo.show makes the stage, the foes and calls run):
 * <ul>
 *   <li><b>fate_blast_demo</b>: you point at the middle foe (push pose, spark line), then a NORMAL blast goes off on it (a detonated mark:
 *   fate_mark_radius, fate_mark_damage).</li>
 *   <li><b>fate_blast_demo_big</b>: the heat fills to 100 first (the fuse hiss, the HUD ring glows), then the same blast, which the
 *   charge turns into a Grossbombe.</li>
 *   <li><b>fate_m1</b>: three blows of Zuendschlaege.</li>
 * </ul>
 */
public final class FateDemo {
	private FateDemo() {}

	private static final Set<String> IDS = Set.of("fate_blast_demo", "fate_blast_demo_big", "fate_m1");

	public static boolean handles(String what) { return IDS.contains(what); }

	public static void run(ServerPlayer p, ServerLevel l, LivingEntity mid, List<Mob> foes, String what) {
		MagicData d = MagicState.get(p);
		d.heat = 0;
		d.bigReady = false;
		d.dirty = true;
		if (what.equals("fate_m1")) {
			for (int i = 0; i < 3; i++) Scheduler.after(15 + i * 10, () -> { if (p.isAlive()) { look(p, mid); FateSkills.combo(p, true); } });
			return;
		}
		boolean big = what.equals("fate_blast_demo_big");
		int t = 15;
		if (big) {
			Scheduler.after(t, () -> { if (p.isAlive()) Fate.addHeat(p, 200f); });
			t += 25;
		}
		Scheduler.after(t, () -> {
			if (!p.isAlive() || !mid.isAlive()) return;
			look(p, mid);
			FateSkills.touch(p, mid, false); // you point at it: the spark line and ring
		});
		Scheduler.after(t + 18, () -> {
			if (!p.isAlive() || !mid.isAlive()) return;
			Vec3 at = mid.position().add(0, mid.getBbHeight() * 0.5, 0);
			BombBlast.explode(p, l, at, (float) Fate.v("fate_mark_radius"), (float) Fate.v("fate_mark_damage"), BombBlast.Kind.NORMAL, mid, false);
		});
	}

	private static void look(ServerPlayer p, LivingEntity at) {
		if (at != null && at.isAlive()) p.lookAt(EntityAnchorArgument.Anchor.EYES, at.getEyePosition());
	}
}
