package com.maxi.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.maxi.paths.mirror.MirrorParry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Mirror: a fireball, wither skull or other explosive shot that the Mirror walker owns (reflected or copied, tagged
 * {@link MirrorParry#TAG}) is chrome, not fire: it hurts creatures but neither breaks a block nor sets one alight.
 * The fireballs ask for this overload (entity, x, y, z, radius, fire, interaction); the explosion still damages entities.
 */
@Mixin(Level.class)
public abstract class MirrorExplosionMixin {
	@WrapMethod(method = "explode(Lnet/minecraft/world/entity/Entity;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;)Lnet/minecraft/world/level/Explosion;")
	private Explosion maxi$chromeExplosion(Entity source, double x, double y, double z, float radius, boolean fire, Level.ExplosionInteraction interaction, Operation<Explosion> original) {
		if (source != null && source.getTags().contains(MirrorParry.TAG)) {
			fire = false;
			interaction = Level.ExplosionInteraction.NONE;
		}
		return original.call(source, x, y, z, radius, fire, interaction);
	}
}
