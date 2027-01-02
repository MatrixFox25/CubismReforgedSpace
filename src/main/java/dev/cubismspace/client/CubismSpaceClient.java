package dev.cubismspace.client;

import dev.cubismspace.CubismSpace;
import dev.cubismspace.Space;
import dev.cubismspace.link.CubismClientLink;
import dev.cubismspace.picture.ClientPictures;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.common.NeoForge;

/** The client side of the mod. A dedicated server never loads this package. */
@Mod(value = CubismSpace.MOD_ID, dist = Dist.CLIENT)
public final class CubismSpaceClient {
	public CubismSpaceClient(IEventBus modBus) {
		modBus.addListener((RegisterDimensionSpecialEffectsEvent event) -> event.register(Space.ID, new SpaceEffects()));
		modBus.addListener(PlanetShaders::register);
		CubismClientLink.show(PlanetPicture.NEAR_SPACE);
		ClientPictures.receiver(PlanetPicture.RECEIVER);
		NeoForge.EVENT_BUS.addListener(SpaceSwimming::onInput);
		NeoForge.EVENT_BUS.addListener(SpaceEffects::onFogColor);
		NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> PlanetPicture.clear());
	}
}
