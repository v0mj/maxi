package com.maxi.mixin.client;

import com.maxi.client.ClientMagic;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Screen shake from heavy impacts (meteor, tremor, ritual). */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow protected abstract void setRotation(float yRot, float xRot);
	@Shadow public abstract float getYRot();
	@Shadow public abstract float getXRot();
	@Shadow protected abstract void setPosition(double x, double y, double z);

	/** Dev film camera: looks at a point a few blocks ahead of the player, circling it or from a fixed side. */
	@Inject(method = "setup", at = @At("TAIL"))
	private void maxi$cine(BlockGetter level, Entity e, boolean detached, boolean mirror, float pt, CallbackInfo ci) {
		int mode = com.maxi.client.DevHook.cine;
		if (mode == 0 || !detached || e.level() == null) return;
		net.minecraft.world.phys.Vec3 fwd = com.maxi.client.DevHook.cineFwd, side = new net.minecraft.world.phys.Vec3(-fwd.z, 0, fwd.x);
		net.minecraft.world.phys.Vec3 base = com.maxi.client.DevHook.anchor != null ? com.maxi.client.DevHook.anchor : e.getPosition(pt);
		net.minecraft.world.phys.Vec3 focus = mode >= 8 ? base.add(0, 1.0 + (mode == 10 ? com.maxi.client.DevHook.shotLook : 0), 0) : base.add(fwd.scale(mode == 4 ? 1.4 : mode == 7 ? 3.5 : 5)).add(0, mode == 4 ? 1.25 : mode == 7 ? 1.2 : 1.6, 0);
		float time = (e.level().getGameTime() - com.maxi.client.DevHook.cineStart) + pt;
		net.minecraft.world.phys.Vec3 at = switch (mode) {
			case 1 -> { // a slow full circle in about 30 s, starting behind the player's shoulder
				double a = time * Math.PI * 2 / 600;
				net.minecraft.world.phys.Vec3 back = fwd.scale(-Math.cos(a)).add(side.scale(Math.sin(a)));
				yield focus.add(back.scale(9)).add(0, 3.2 + Math.sin(time * 0.01) * 1.2, 0);
			}
			case 2 -> focus.add(side.scale(7)).add(fwd.scale(-1)).add(0, 1.8, 0);
			case 4 -> focus.add(side.scale(-3.2)).add(fwd.scale(-1.2)).add(0, 1.6, 0); // close-up from the side, a little above
			case 5 -> focus.add(fwd.scale(-7)).add(side.scale(-2.5)).add(0, 5, 0); // high, behind the shoulder
			case 6 -> focus.add(fwd.scale(-1.5)).add(side.scale(-3.8)).add(0, -0.7, 0); // low, beside you, looking up along the shot
			case 7 -> focus.add(fwd.scale(-5.5)).add(side.scale(-4.5)).add(0, 1.6, 0); // three-quarter view from behind the shoulder, close enough to read
			case 8 -> focus.add(fwd.scale(-0.05)).add(0, 6, 0); // straight down onto the player (pose checks)
			case 9 -> focus.add(side.scale(5)); // pure profile from the player's right (pose checks)
			case 10 -> { // check camera: at a fixed angle round the body's own facing, level with the chest
				float by = (e instanceof net.minecraft.world.entity.LivingEntity le ? Mth.rotLerp(pt, le.yBodyRotO, le.yBodyRot) : e.getYRot()) * Mth.DEG_TO_RAD;
				net.minecraft.world.phys.Vec3 f = new net.minecraft.world.phys.Vec3(-Mth.sin(by), 0, Mth.cos(by)), right = new net.minecraft.world.phys.Vec3(-f.z, 0, f.x);
				double a = com.maxi.client.DevHook.shotAngle * Mth.DEG_TO_RAD;
				yield focus.add(f.scale(Math.cos(a)).add(right.scale(Math.sin(a))).scale(com.maxi.client.DevHook.shotDist)).add(0, com.maxi.client.DevHook.shotLift - com.maxi.client.DevHook.shotLook, 0);
			}
			default -> focus.add(fwd.scale(9)).add(side.scale(3)).add(0, 2.5, 0);
		};
		net.minecraft.world.phys.Vec3 d = focus.subtract(at);
		float yRot = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
		float xRot = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
		setPosition(at.x, at.y, at.z);
		setRotation(yRot, xRot);
	}

	/** Rebirth cutscene: the camera circles the cocoon (Cutscene). */
	@Inject(method = "setup", at = @At("TAIL"))
	private void maxi$cutscene(BlockGetter level, Entity e, boolean detached, boolean mirror, float pt, CallbackInfo ci) {
		if (!com.maxi.client.Cutscene.active() || e.level() == null) return;
		net.minecraft.world.phys.Vec3 at = com.maxi.client.Cutscene.cameraAt(pt), d = com.maxi.client.Cutscene.focus().subtract(at);
		setPosition(at.x, at.y, at.z);
		setRotation((float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f, (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG));
	}

	/** Skeleton rip: the caster's and the victim's cutscene camera (RipClient.Cam). */
	@Inject(method = "setup", at = @At("TAIL"))
	private void maxi$rip(BlockGetter level, Entity e, boolean detached, boolean mirror, float pt, CallbackInfo ci) {
		if (!com.maxi.client.fx.RipClient.Cam.active() || e.level() == null) return;
		net.minecraft.world.phys.Vec3[] s = com.maxi.client.fx.RipClient.Cam.shot(pt);
		if (s == null) return;
		net.minecraft.world.phys.Vec3 d = s[1].subtract(s[0]);
		setPosition(s[0].x, s[0].y, s[0].z);
		setRotation((float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f, (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG));
	}

	@Inject(method = "setup", at = @At("TAIL"))
	private void maxi$shake(BlockGetter level, Entity e, boolean detached, boolean mirror, float pt, CallbackInfo ci) {
		if (ClientMagic.shakeTicks <= 0 || ClientMagic.shakeMax <= 0) return;
		float k = ClientMagic.shake * ((ClientMagic.shakeTicks - pt) / ClientMagic.shakeMax);
		if (k <= 0) return;
		float t = (e.tickCount + pt) * 1.9f;
		float dy = (Mth.sin(t * 1.3f) + Mth.sin(t * 2.7f) * 0.5f) * k * 1.2f;
		float dx = (Mth.cos(t * 1.7f) + Mth.sin(t * 3.1f) * 0.5f) * k * 1.0f;
		setRotation(getYRot() + dy, getXRot() + dx);
	}
}
