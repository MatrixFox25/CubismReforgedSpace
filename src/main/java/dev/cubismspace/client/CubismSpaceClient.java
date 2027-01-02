package dev.cubismspace.client;

import dev.cubismspace.CubismSpace;
import dev.cubismspace.Space;
import dev.cubismspace.link.CubismClientLink;
import dev.cubismspace.picture.ClientPictures;
import dev.cubismspace.portal.PortalSettings;
import dev.cubismspace.portal.SpacePortal;
import dev.cubismspace.ship.Crew;
import dev.cubismspace.ship.Seats;
import dev.cubismspace.ship.Ships;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.common.NeoForge;
import qouteall.imm_ptl.core.ClientWorldLoader;
import qouteall.imm_ptl.core.render.PortalEntityRenderer;

/** The client side of the mod. A dedicated server never loads this package. */
@Mod(value = CubismSpace.MOD_ID, dist = Dist.CLIENT)
public final class CubismSpaceClient {
	public CubismSpaceClient(IEventBus modBus, ModContainer mod) {
		mod.registerConfig(ModConfig.Type.CLIENT, PortalSettings.CLIENT);
		modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerEntityRenderer(SpacePortal.TYPE, PortalEntityRenderer::new));
		modBus.addListener((RegisterDimensionSpecialEffectsEvent event) -> event.register(Space.ID, new SpaceEffects()));
		modBus.addListener(PlanetShaders::register);
		CubismClientLink.floatIn(Space.LEVEL);
		CubismClientLink.show(PlanetPicture.NEAR_SPACE);
		if (Ships.LOADED) {
			Crew.client(ClientWorldLoader::getOptionalWorld, CubismSpaceClient::turnHand, Seats::turn);
		}
		ClientPictures.receiver(PlanetPicture.RECEIVER);
		NeoForge.EVENT_BUS.addListener(SpaceEffects::onFogColor);
		NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> PlanetPicture.clear());
	}

	/** The held item sways behind the look. When only the numbers of the look change, it must not swing. */
	private static void turnHand(Player player, float yaw, float pitch) {
		LocalPlayer self = (LocalPlayer) player;
		self.yBob += yaw;
		self.yBobO += yaw;
		self.xBob += pitch;
		self.xBobO += pitch;
	}
}
