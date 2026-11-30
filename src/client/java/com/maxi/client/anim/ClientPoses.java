package com.maxi.client.anim;

import com.maxi.boss.*;
import com.maxi.magic.Pose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Keyframed casting poses for the humanoid bosses (players use PlayerCasting + PAL). */
public final class ClientPoses {
	private ClientPoses() {}

	/** Piecewise smooth interpolation over (time, value) pairs. */
	static float key(float p, float... tv) {
		if (p <= tv[0]) return tv[1];
		for (int i = 2; i < tv.length; i += 2) {
			if (p <= tv[i]) {
				float t = (p - tv[i - 2]) / (tv[i] - tv[i - 2]);
				t = t * t * (3 - 2 * t);
				return Mth.lerp(t, tv[i - 1], tv[i + 1]);
			}
		}
		return tv[tv.length - 1];
	}

	static void blend(ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}

	public static void applyBoss(HumanoidModel<?> m, BossBase b, float age) {
		Pose pose = switch (b) {
			case Urgrund u -> switch (b.anim()) { case Urgrund.SLAM -> Pose.SLAM; case Urgrund.SUMMON -> Pose.RAISE; case Urgrund.SHIFT -> Pose.CHANNEL; default -> Pose.PUSH; };
			case BloodCountess c -> switch (b.anim()) { case BloodCountess.BIND -> Pose.PUSH; case BloodCountess.DRINK -> Pose.PULL; case BloodCountess.BLINK -> Pose.CHANNEL; default -> Pose.THRUST; };
			case BoneKing k -> switch (b.anim()) { case BoneKing.SUMMON -> Pose.RAISE; case BoneKing.CAGE -> Pose.SLAM; default -> Pose.PUSH; };
			default -> Pose.NONE;
		};
		int len = pose == Pose.CHANNEL ? 40 : 22;
		float p = (b.animAge() + (age - (int) age)) / len;
		if (b.anim() == 0 || p < 0 || p > 1) return;
		apply(m, pose, p, age);
	}

	public static void apply(HumanoidModel<?> m, Pose pose, float p, float age) {
		float w = Math.min(Mth.clamp(p / 0.12f, 0, 1), Mth.clamp((1 - p) / 0.22f, 0, 1));
		w = w * w * (3 - 2 * w);
		ModelPart ra = m.rightArm, la = m.leftArm, body = m.body, head = m.head;
		switch (pose) {
			case THRUST -> {
				blend(ra, w, key(p, 0, -0.3f, 0.25f, -2.5f, 0.42f, -1.65f, 1, -1.55f), key(p, 0, 0, 0.25f, 0.35f, 0.42f, -0.1f), 0.1f);
				blend(la, w, key(p, 0, 0, 0.42f, 0.55f), 0, -0.25f);
				body.yRot = Mth.lerp(w, body.yRot, key(p, 0, 0, 0.25f, 0.35f, 0.42f, -0.3f, 1, -0.25f));
			}
			case PUSH -> {
				float x = key(p, 0, -0.2f, 0.25f, -0.8f, 0.42f, -1.7f, 1, -1.6f);
				blend(ra, w, x, -0.15f, 0.05f);
				blend(la, w, x, 0.15f, -0.05f);
				body.xRot = Mth.lerp(w, body.xRot, key(p, 0.25f, -0.1f, 0.42f, 0.15f));
			}
			case RAISE -> {
				float x = key(p, 0, -0.3f, 0.4f, -2.9f);
				blend(ra, w, x, 0, 0.35f);
				blend(la, w, x, 0, -0.35f);
				head.xRot = Mth.lerp(w, head.xRot, -0.45f);
			}
			case SLAM -> {
				float x = key(p, 0, -0.2f, 0.35f, -3.0f, 0.5f, -0.9f, 1, -0.8f);
				blend(ra, w, x, -0.1f, 0.15f);
				blend(la, w, x, 0.1f, -0.15f);
				body.xRot = Mth.lerp(w, body.xRot, key(p, 0, 0, 0.35f, -0.15f, 0.5f, 0.45f, 1, 0.35f));
				head.xRot = Mth.lerp(w, head.xRot, key(p, 0.35f, -0.4f, 0.5f, 0.35f));
			}
			case SWEEP -> {
				blend(ra, w, key(p, 0, -1.2f, 0.5f, -1.45f, 1, -1.3f), key(p, 0, -1.0f, 0.2f, -1.15f, 0.5f, 1.0f, 1, 0.9f), 0.1f);
				blend(la, w, 0.35f, 0, -0.3f);
				body.yRot = Mth.lerp(w, body.yRot, key(p, 0, 0.3f, 0.2f, 0.45f, 0.5f, -0.45f, 1, -0.35f));
			}
			case PULL -> {
				float x = key(p, 0, -1.6f, 0.45f, -1.7f, 0.75f, -0.35f);
				blend(ra, w, x, key(p, 0.45f, -0.2f, 0.75f, 0.2f), 0.2f);
				blend(la, w, x, key(p, 0.45f, 0.2f, 0.75f, -0.2f), -0.2f);
				body.xRot = Mth.lerp(w, body.xRot, key(p, 0.45f, 0.1f, 0.75f, -0.12f));
			}
			case CHANNEL -> {
				float tr = Mth.sin(age * 1.3f) * 0.05f;
				blend(ra, w, -2.0f + tr, -0.2f, 0.75f);
				blend(la, w, -2.0f - tr, 0.2f, -0.75f);
				head.xRot = Mth.lerp(w, head.xRot, -0.3f);
			}
			case SELF -> {
				blend(ra, w, -1.05f, -0.75f, 0);
				blend(la, w, -1.05f, 0.75f, 0);
				body.xRot = Mth.lerp(w, body.xRot, 0.2f);
				head.xRot = Mth.lerp(w, head.xRot, 0.35f);
			}
			case LEAP -> {
				float x = key(p, 0, 0.6f, 0.35f, -2.7f, 1, -2.4f);
				blend(ra, w, x, 0, 0.3f);
				blend(la, w, x, 0, -0.3f);
				m.rightLeg.xRot = Mth.lerp(w, m.rightLeg.xRot, key(p, 0, 0.3f, 0.35f, -0.7f));
				m.leftLeg.xRot = Mth.lerp(w, m.leftLeg.xRot, key(p, 0, -0.2f, 0.35f, 0.45f));
			}
			case CHARGE -> {
				// gathering stance: knees bent, arms spread low with open palms, head bowed, slow breathing sway
				float br = Mth.sin(age * 0.12f);
				blend(ra, w, -0.35f + br * 0.06f, 0.1f, 0.62f + br * 0.05f);
				blend(la, w, -0.35f + br * 0.06f, -0.1f, -0.62f - br * 0.05f);
				body.xRot = Mth.lerp(w, body.xRot, 0.18f + br * 0.02f);
				head.xRot = Mth.lerp(w, head.xRot, 0.32f);
				m.rightLeg.xRot = Mth.lerp(w, m.rightLeg.xRot, -0.32f);
				m.leftLeg.xRot = Mth.lerp(w, m.leftLeg.xRot, 0.22f);
				m.rightLeg.zRot = Mth.lerp(w, m.rightLeg.zRot, 0.12f);
				m.leftLeg.zRot = Mth.lerp(w, m.leftLeg.zRot, -0.12f);
			}
			default -> {}
		}
		m.hat.copyFrom(head);
	}
}
