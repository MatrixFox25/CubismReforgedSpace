package dev.cubismspace.mixin;

import dev.cubismspace.Weightlessness;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {
	/** An elytra needs air. The client and the server both ask here, and there is no event. */
	@Inject(method = "tryToStartFallFlying", at = @At("HEAD"), cancellable = true)
	private void cubismspace$noGliding(CallbackInfoReturnable<Boolean> cir) {
		if (Weightlessness.in(((Player) (Object) this).level())) {
			cir.setReturnValue(false);
		}
	}
}
