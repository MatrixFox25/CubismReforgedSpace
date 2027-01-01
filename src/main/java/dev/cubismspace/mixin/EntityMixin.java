package dev.cubismspace.mixin;

import dev.cubismspace.Weightlessness;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
	@Shadow public abstract Level level();

	/**
	 * Every entity asks here for its gravity: living ones, items, arrows, falling blocks and vehicles. NeoForge has no event for
	 * it, and the gravity attribute is only for living ones.
	 */
	@Inject(method = "getGravity", at = @At("HEAD"), cancellable = true)
	private void cubismspace$noGravity(CallbackInfoReturnable<Double> cir) {
		if (Weightlessness.in(this.level())) {
			cir.setReturnValue(0.0);
		}
	}

	/** Space has no bottom. Vanilla hurts or removes what is 64 blocks under the lowest block, and has no event for it. */
	@Inject(method = "checkBelowWorld", at = @At("HEAD"), cancellable = true)
	private void cubismspace$noVoid(CallbackInfo ci) {
		if (Weightlessness.in(this.level())) {
			ci.cancel();
		}
	}
}
