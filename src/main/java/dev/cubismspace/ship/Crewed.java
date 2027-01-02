package dev.cubismspace.ship;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Every entity, which can be one of the crew of a ship. What it holds is never saved with the entity. */
public interface Crewed {
	@Nullable Footing cubismspace$footing();

	void cubismspace$setFooting(@Nullable Footing footing);

	/** The up of the seat that an entity just got up from, or null. */
	@Nullable Vec3 cubismspace$gotUp();

	void cubismspace$setGotUp(@Nullable Vec3 up);
}
