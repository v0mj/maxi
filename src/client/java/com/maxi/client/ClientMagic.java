package com.maxi.client;

import com.maxi.fx.GlowOptions;
import com.maxi.magic.MagicData;
import com.maxi.magic.Pose;
import com.maxi.magic.PathType;
import com.maxi.net.Net;
import com.maxi.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** Client mirror of the player's magic plus purely visual client state. */
public final class ClientMagic {
	public static final MagicData DATA = new MagicData();
	public static boolean skillMode;
	public static int selected;
	public static long lastCast;
	/** Slot of the skill currently being held, or -1. */
	public static int channelSlot = -1;

	/** anim: skill id sent with the pose; PlayerCasting prefers a player animation of that name. */
	public record PoseState(Pose pose, int startAge, int ticks, String anim) {}
	public static final Map<Integer, PoseState> POSES = new HashMap<>();

	/** Who is charging right now (entity id -> state). */
	public static final Map<Integer, Charge> CHARGERS = new HashMap<>();

	public static final class Charge {
		public final int start;
		public int end = -1, mask;
		Charge(int start, int mask) { this.start = start; this.mask = mask; }
		/** 0..1, eased in over 10 ticks and out over 10 after stopping. */
		public float intensity(float age) {
			float in = Math.min(1f, (age - start) / 10f);
			float out = end < 0 ? 1f : 1f - (age - end) / 10f;
			float k = Math.max(0f, Math.min(in, out));
			return k * k * (3 - 2 * k);
		}
		public PathType[] paths() {
			java.util.List<PathType> l = new java.util.ArrayList<>();
			for (PathType p : PathType.values()) if ((mask & (1 << p.ordinal())) != 0) l.add(p);
			return l.toArray(new PathType[0]);
		}
	}

	public static void onChargeFx(Net.ChargeFxS2C msg) {
		ClientLevel l = Minecraft.getInstance().level;
		if (l == null) return;
		Entity e = l.getEntity(msg.entity());
		if (e == null) return;
		Charge c = CHARGERS.get(msg.entity());
		if (msg.mask() == 0) { if (c != null && c.end < 0) c.end = e.tickCount; return; }
		if (c == null || c.end >= 0) CHARGERS.put(msg.entity(), new Charge(e.tickCount, msg.mask()));
		else c.mask = msg.mask();
	}

	public static float shake;
	public static int shakeTicks, shakeMax;

	private ClientMagic() {}

	public static boolean hasMagic() { return !DATA.paths.isEmpty(); }


	public static void onSync(Net.SyncS2C msg) {
		DATA.loadInto(msg.data());
		if (!hasMagic()) skillMode = false;
	}

	public static void onPose(Net.PoseS2C msg) {
		ClientLevel l = Minecraft.getInstance().level;
		if (l == null) return;
		Entity e = l.getEntity(msg.entity());
		if (e == null) return;
		com.maxi.client.anim.WeaponSwing.onPose(e, msg.anim(), msg.ticks());
		WeaponShow.onPose(e, msg.anim(), msg.ticks());
		POSES.put(msg.entity(), new PoseState(Pose.byIndex(msg.pose()), e.tickCount, msg.ticks(), msg.anim()));
	}

	public static void onShake(Net.ShakeS2C msg) {
		if (msg.strength() >= shake * (shakeMax == 0 ? 0 : (float) shakeTicks / shakeMax)) {
			shake = msg.strength();
			shakeTicks = shakeMax = msg.ticks();
		}
	}

	/** Particle streams between two points: 1 = flowing toward b, 2 = writhing tendril, 3 = soul stream. */
	public static void onBeam(Net.BeamS2C b) {
		ClientLevel l = Minecraft.getInstance().level;
		if (l == null) return;
		RandomSource r = l.random;
		Vec3 a = new Vec3(b.x1(), b.y1(), b.z1()), c = new Vec3(b.x2(), b.y2(), b.z2());
		Vec3 d = c.subtract(a);
		double len = d.length();
		int n = (int) Math.min(24, Math.max(3, len * 0.8));
		Vec3 dir = d.normalize();
		for (int i = 0; i < n; i++) {
			double t = i / (double) n;
			double wob = Math.sin(t * Math.PI) * (b.kind() == 2 ? 0.6 : 0.35);
			Vec3 at = a.add(d.scale(t)).add(Math.sin(t * 9 + r.nextFloat()) * wob, Math.cos(t * 7) * wob * 0.6, Math.cos(t * 9) * wob);
			switch (b.kind()) {
				case 1 -> {
					Vec3 v = dir.scale(len / 14.0);
					l.addParticle(new GlowOptions(ModParticles.GLOW, b.color(), 0.35f, 14, 0), at.x, at.y, at.z, v.x, v.y, v.z);
					if (i % 2 == 0) l.addParticle(new GlowOptions(ModParticles.BLOOD, 0x8A0010, 0.14f, 14, 0), at.x, at.y, at.z, v.x, v.y, v.z);
				}
				case 3 -> {
					Vec3 v = dir.scale(len / 16.0);
					l.addParticle(i % 2 == 0 ? net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME : net.minecraft.core.particles.ParticleTypes.SOUL, at.x, at.y, at.z, v.x * 0.6, v.y * 0.6, v.z * 0.6);
				}
				default -> l.addParticle(new GlowOptions(ModParticles.GLOW, b.color(), 0.3f, 12, 0), at.x, at.y, at.z, 0, 0, 0);
			}
		}
	}

	public static void tick() {
		if (shakeTicks > 0) shakeTicks--;
		else shake = 0;
		com.maxi.client.anim.PlayerCasting.tick();
		com.maxi.client.fx.HolyFxClient.tick();
		com.maxi.client.fx.BloodFxClient.tick();
		com.maxi.client.fx.RipClient.tick();
		com.maxi.client.fx.OvergrowthClient.tick();
		com.maxi.client.fx.DecayClient.tick();
		long perfT0 = com.maxi.client.perf.ClientPerf.begin();
		com.maxi.client.anim.WeaponSwing.tick();
		WeaponShow.tick();
		com.maxi.client.perf.ClientPerf.endTick("WeaponSwing.tick + WeaponShow.tick", perfT0);
		Cutscene.tick();
		ClientLevel l = Minecraft.getInstance().level;
		if (l == null) { POSES.clear(); return; }
		CHARGERS.entrySet().removeIf(en -> {
			Entity ce = l.getEntity(en.getKey());
			return ce == null || (en.getValue().end >= 0 && ce.tickCount - en.getValue().end > 12);
		});
		POSES.entrySet().removeIf(e -> {
			Entity en = l.getEntity(e.getKey());
			return en == null || en.tickCount - e.getValue().startAge() > e.getValue().ticks() + 2;
		});
	}
}
