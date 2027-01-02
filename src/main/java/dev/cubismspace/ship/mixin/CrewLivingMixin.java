package dev.cubismspace.ship.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.cubismspace.ship.Crew;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;

/** Here vanilla pulls a body, slows it down and takes the keys, all along the axes of the level. */
@Mixin(LivingEntity.class)
public abstract class CrewLivingMixin {
	@WrapMethod(method = "travel")
	private void cubismspace$travelOnDeck(Vec3 input, Operation<Void> original) {
		Crew.onDeckAxes((LivingEntity) (Object) this, () -> original.call(input));
	}
}
