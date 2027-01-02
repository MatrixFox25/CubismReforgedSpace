package dev.cubismspace.ship.mixin;

import dev.cubismspace.ship.Crew;
import dev.ryanhcode.sable.api.entity.EntitySubLevelUtil;
import net.minecraft.world.entity.Entity;
import org.joml.Quaterniondc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sable asks these two methods how an entity stands. They tell nothing, and are there for other mods to fill. */
@Mixin(value = EntitySubLevelUtil.class, remap = false)
public abstract class EntitySubLevelUtilMixin {
	@Inject(method = "getCustomEntityOrientation", at = @At("HEAD"), cancellable = true)
	private static void cubismspace$crewStands(Entity entity, float partialTicks, CallbackInfoReturnable<Quaterniondc> cir) {
		Quaterniondc orientation = Crew.orientation(entity, partialTicks);
		if (orientation != null) {
			cir.setReturnValue(orientation);
		}
	}

	@Inject(method = "hasCustomEntityOrientation", at = @At("HEAD"), cancellable = true)
	private static void cubismspace$crewHasFooting(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (Crew.orientation(entity, 1.0F) != null) {
			cir.setReturnValue(true);
		}
	}
}
