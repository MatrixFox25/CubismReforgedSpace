package dev.cubismspace.client;

import dev.cubismspace.CubismSpace;
import dev.cubismspace.Space;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.common.NeoForge;

/** The client side of the mod. A dedicated server never loads this package. */
@Mod(value = CubismSpace.MOD_ID, dist = Dist.CLIENT)
public final class CubismSpaceClient {
	public CubismSpaceClient(IEventBus modBus) {
		modBus.addListener((RegisterDimensionSpecialEffectsEvent event) -> event.register(Space.ID, new SpaceEffects()));
		NeoForge.EVENT_BUS.addListener(SpaceSwimming::onInput);
	}
}
