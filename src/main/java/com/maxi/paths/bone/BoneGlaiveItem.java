package com.maxi.paths.bone;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.component.Unbreakable;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Supplier;

/**
 * The spine glaive: a vertebral column with a fang for a head. Never carried: drawn into an empty hand while the bone
 * path attacks (client WeaponShow), from the Blockbench model blockbench/bone_glaive.bbmodel.
 */
public class BoneGlaiveItem extends SwordItem implements GeoItem {
	/** Set by the client entry point (main code may not see client classes). */
	public static Supplier<Object> RENDER_PROVIDER;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private Object provider;

	public BoneGlaiveItem(Properties props) {
		super(Tiers.NETHERITE, props.attributes(SwordItem.createAttributes(Tiers.NETHERITE, 4, -2.6f))
				.component(DataComponents.UNBREAKABLE, new Unbreakable(false)).fireResistant().stacksTo(1));
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "idle", 0, s -> s.setAndContinue(RawAnimation.begin().thenLoop("loop"))));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

	@Override
	public Object getRenderProvider() {
		if (provider == null && RENDER_PROVIDER != null) provider = RENDER_PROVIDER.get();
		return provider;
	}
}
