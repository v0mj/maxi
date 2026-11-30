package com.maxi.mixin.client;

import com.maxi.client.anim.WeaponSwing;
import com.maxi.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * First person with the blood scythe: vanilla's attack swing and the re-equip dip are switched off; the blows
 * themselves show the body model (WeaponSwing, PAL first-person mode).
 */
@Mixin(ItemInHandRenderer.class)
public abstract class FirstPersonScytheMixin {
	private static boolean maxi$scythe() {
		var p = Minecraft.getInstance().player;
		return p != null && com.maxi.client.WeaponShow.showing(p, ModItems.BLOOD_SCYTHE);
	}

	/** float arguments of renderArmWithItem: partialTicks (0), pitch (1), swingProgress (2), equippedProgress (3). */
	@ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private float maxi$noVanillaSwing(float swing) {
		return maxi$scythe() ? 0f : swing;
	}

	@ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
	private float maxi$noEquipDip(float equipped) {
		var p = Minecraft.getInstance().player;
		return maxi$scythe() && p != null && WeaponSwing.active(p.getId()) ? 0f : equipped;
	}
}
