package com.maxi.client.fx;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Pose keyframe effects of the bone path (particle keyframes in animations/player_rig.animation.json): plain vanilla particles. */
public final class BoneFxClient {
	private BoneFxClient() {}

	public static void keyframe(Level w, String effect, Vec3 at) {
		// your own hands in first person: the bits would burst right in front of the lens
		var mc = net.minecraft.client.Minecraft.getInstance();
		if (mc.options.getCameraType().isFirstPerson() && mc.gameRenderer.getMainCamera().getPosition().distanceTo(at) < 2.5) return;
		RandomSource r = w.random;
		int n = switch (effect) { case "bone_burst", "bone_crown" -> 10; default -> 5; };
		for (int i = 0; i < n; i++) {
			double vx = r.nextGaussian() * 0.08, vy = 0.05 + r.nextDouble() * 0.12, vz = r.nextGaussian() * 0.08;
			if (i % 2 == 0) w.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), at.x, at.y, at.z, vx, vy, vz);
			else w.addParticle(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BONE)), at.x, at.y, at.z, vx, vy, vz);
		}
		if (!effect.equals("bone_dust")) w.addParticle(ParticleTypes.POOF, at.x, at.y, at.z, 0, 0.02, 0);
	}
}
