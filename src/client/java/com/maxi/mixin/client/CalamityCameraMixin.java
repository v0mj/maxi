package com.maxi.mixin.client;

import com.maxi.client.fate.CalamityCutscene;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Scripted camera scenes (CalamityCutscene, now only the Mirror mastery's): the director's camera (CalamityCutscene.pose), after the game and the other cutscenes have set theirs. */
@Mixin(Camera.class)
public abstract class CalamityCameraMixin {
	@Shadow protected abstract void setRotation(float yRot, float xRot);
	@Shadow protected abstract void setPosition(double x, double y, double z);

	@Inject(method = "setup", at = @At("TAIL"))
	private void maxi$calamity(BlockGetter level, Entity e, boolean detached, boolean mirror, float pt, CallbackInfo ci) {
		if (!CalamityCutscene.active() || e.level() == null) return;
		Camera self = (Camera) (Object) this;
		Vector3f look = self.getLookVector();
		float[] p = CalamityCutscene.pose(pt, self.getPosition(), new Vec3(look.x, look.y, look.z));
		if (p == null) return;
		setPosition(p[0], p[1], p[2]);
		setRotation(p[3], p[4]);
	}
}
