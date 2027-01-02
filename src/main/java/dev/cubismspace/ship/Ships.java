package dev.cubismspace.ship;

import net.minecraft.world.entity.Entity;
import net.neoforged.fml.loading.LoadingModList;

/** What the rest of the mod asks about ships. No class of Sable is named here, so it loads without that mod. */
public final class Ships {
	/** Asked from the mixin setup too, before the list of mods is complete. */
	public static final boolean LOADED = LoadingModList.get().getModFileById("sable") != null;

	/** The share of the full pull that the crew of a ship in space has toward its deck, or -1 for everyone else. */
	public static double crewPull(Entity entity) {
		return LOADED ? Crew.pull(entity) : -1.0;
	}

	private Ships() {
	}
}
