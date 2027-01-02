package dev.cubismspace.ship;

import org.jetbrains.annotations.Nullable;

/** Every entity, which can be one of the crew of a ship. What it holds is never saved with the entity. */
public interface Crewed {
	@Nullable Footing cubismspace$footing();

	void cubismspace$setFooting(@Nullable Footing footing);
}
