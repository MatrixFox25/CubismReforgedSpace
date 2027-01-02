package dev.cubismspace.ship.mixin;

import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Immersive Portals looks at the last two steps of a ship to see which portals it flew through. Cubism stores the sky around the
 * planet far away from its faces, so a ship that comes down to a face is set somewhere else between two steps. Taken for a flight,
 * that led through another portal: the ship was gone, thousands of blocks out in space. There is no event for this.
 */
@Mixin(targets = "qouteall.imm_ptl.core.compat.sable_straddle.IPShipCrossingDetector", remap = false)
public abstract class ShipCrossingMixin {
	/** More than the fastest ship flies in a tick, and less than the way between two places of the storage. */
	@Unique private static final double cubismspace$FAR = 64.0;
	@Unique private static final Map<ServerSubLevel, Vector3d> cubismspace$LAST = new WeakHashMap<>();

	@Shadow
	static void forget(UUID ship) {
		throw new AssertionError();
	}

	@Inject(method = "capture", at = @At("HEAD"))
	private static void cubismspace$forgetBeforeJump(ServerSubLevel ship, CallbackInfo ci) {
		Pose3dc from = ship.lastPose();
		Vector3d last = cubismspace$LAST.get(ship);
		if (last != null && last.distance(from.position()) > cubismspace$FAR) {
			forget(ship.getUniqueId());
		}
		cubismspace$LAST.put(ship, new Vector3d(ship.logicalPose().position()));
	}
}
