package dev.cubismspace.ship;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.mixinhelpers.camera.camera_rotation.EntitySubLevelRotationHelper;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.function.BooleanSupplier;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import qouteall.imm_ptl.core.compat.sable_straddle.IPSeatProxiesClientAccess;

/** How the client turns those who sit in a ship. */
public final class Seats {
	/**
	 * Sable is asked, and not the ship under the seat: while a ship is halfway through a portal, Immersive Portals puts its
	 * riders on a stand-in on the other side, and tells Sable how that one is turned.
	 */
	public static @Nullable Quaternionf turn(Entity entity, float partialTicks) {
		Quaterniond turn = EntitySubLevelRotationHelper.getSubLevelInheritedOrientation(entity,
			ship -> ((ClientSubLevel) ship).renderPose(partialTicks), EntitySubLevelRotationHelper.Type.ENTITY);
		return turn == null ? null : new Quaternionf(turn);
	}

	/**
	 * Sits a player down. When a ship has arrived behind a portal, its riders go from the stand-ins to the real seats. Both count
	 * the look in the frame of the ship, and Immersive Portals puts it back as it was. But Sable takes it for one in the level. If
	 * its hook comes second, the view turned by as much as the ship lies over, and on the way back once more.
	 */
	public static boolean keepLook(LocalPlayer player, BooleanSupplier sit) {
		Entity before = player.getVehicle();
		boolean standIn = before == null ? IPSeatProxiesClientAccess.pendingLook : Sable.HELPER.getContaining(before) == null && turn(player, 1.0F) != null;
		float yaw = player.getYRot();
		float lastYaw = player.yRotO;
		float pitch = player.getXRot();
		float lastPitch = player.xRotO;
		if (!sit.getAsBoolean()) {
			return false;
		}
		if (standIn && player.getVehicle() != null && Sable.HELPER.getContaining(player.getVehicle()) != null) {
			player.setYRot(yaw);
			player.yRotO = lastYaw;
			player.setXRot(pitch);
			player.xRotO = lastPitch;
			player.setYHeadRot(yaw);
			player.yHeadRotO = lastYaw;
		}
		return true;
	}

	private Seats() {
	}
}
