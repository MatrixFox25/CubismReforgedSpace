package dev.cubismspace.ship.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.cubismspace.ship.Crew;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;

/** An item has no method of its own for how it falls and slides. */
@Mixin(ItemEntity.class)
public abstract class CrewItemMixin {
	@WrapMethod(method = "tick")
	private void cubismspace$tickOnDeck(Operation<Void> original) {
		Crew.onDeckAxes((ItemEntity) (Object) this, original::call);
	}
}
