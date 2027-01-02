package dev.cubismspace.ship.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.cubismspace.ship.Seats;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/** The event for sitting down comes before Sable and Immersive Portals turn the look. This has to come after both. */
@Mixin(value = LocalPlayer.class, priority = 1500)
public abstract class CrewLocalPlayerMixin {
	@WrapMethod(method = "startRiding(Lnet/minecraft/world/entity/Entity;Z)Z")
	private boolean cubismspace$keepLook(Entity vehicle, boolean force, Operation<Boolean> original) {
		return Seats.keepLook((LocalPlayer) (Object) this, () -> original.call(vehicle, force));
	}
}
