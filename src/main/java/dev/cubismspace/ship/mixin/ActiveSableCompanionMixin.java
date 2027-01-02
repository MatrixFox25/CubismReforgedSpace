package dev.cubismspace.ship.mixin;

import dev.cubismspace.ship.Crew;
import dev.ryanhcode.sable.ActiveSableCompanion;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.world.entity.Entity;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;

/** Where the feet are decides which block is under them. The method of Sable leaves out how high the eyes are over the place of the entity. */
@Mixin(value = ActiveSableCompanion.class, remap = false)
public abstract class ActiveSableCompanionMixin implements SableCompanion {
	@Override
	public Vector3d getFeetPos(Entity entity, float distanceDown, Quaterniondc orientation) {
		return orientation == null ? SableCompanion.super.getFeetPos(entity, distanceDown, null) : Crew.feet(entity, distanceDown, orientation);
	}
}
