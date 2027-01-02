package dev.cubismspace.portal;

import dev.cubismspace.CubismSpace;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.RegisterEvent;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.imm_ptl.core.portal.global_portals.GlobalTrackedPortal;

/**
 * One side of the cube of portals around a planet. Immersive Portals takes a portal for broken when its middle is far below the
 * world, which is so under every planet, and it loads and draws a portal of this size from everywhere in the dimension.
 */
public final class SpacePortal extends GlobalTrackedPortal {
	/**
	 * How near a player has to be to a portal before the server loads what is behind it. The client draws it from a bit nearer,
	 * so the chunks are there when it starts to.
	 */
	public static final double LOAD_DISTANCE = 256.0;

	public static final EntityType<SpacePortal> TYPE = createPortalEntityType(SpacePortal::new);

	public SpacePortal(EntityType<?> type, Level level) {
		super(type, level);
	}

	static void register(RegisterEvent event) {
		event.register(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(CubismSpace.MOD_ID, "portal"), () -> TYPE);
	}

	/**
	 * Immersive Portals loads the other side of a global portal for everyone within 4,096 blocks of it, and goes by this distance.
	 * So on the server a portal that is not near is not there at all, and the overworld can unload.
	 */
	@Override
	public double getDistanceToNearestPointInPortal(Vec3 point) {
		double distance = super.getDistanceToNearestPointInPortal(point);
		return this.level().isClientSide || distance < LOAD_DISTANCE ? distance : Double.POSITIVE_INFINITY;
	}

	@Override
	public boolean isRoughlyVisibleTo(Vec3 camera) {
		return this.getDistanceToNearestPointInPortal(camera) < PortalSettings.drawDistance() && super.isRoughlyVisibleTo(camera);
	}

	@Override
	public boolean isPortalValid() {
		return this.getDestDim() != null && this.getDestPos() != null && this.getAxisW() != null && this.getAxisH() != null
			&& this.getWidth() > 0.0 && this.getHeight() > 0.0;
	}

	/** True for a portal of this mod, so that the portals of others stay when these are made again. */
	static boolean is(Portal portal) {
		return portal instanceof SpacePortal;
	}
}
