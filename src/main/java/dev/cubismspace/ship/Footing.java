package dev.cubismspace.ship;

import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.LevelPoseProviderExtension;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/** How one of the crew stands: on which ship, and how it is pulled. */
public final class Footing {
	/** The ship. While it goes through a portal, this is for some time the one in the level on the other side. */
	SubLevel ship;
	/** What to add to a place in the level of the ship, to get the place in the level of the entity. */
	Vec3 shift;
	/** The pull in the frame of the ship, 1 long for the full pull. */
	Vec3 pull = Vec3.ZERO;
	/** For how many ticks the ship has not been found. At a portal it is gone for a moment. */
	int lost;
	/** The level of the entity, and the tick in which it came there through a portal, or -1 when its feet have touched the deck since. */
	Level level;
	int arrived = -1;
	/** The height of the feet over the lowest corner of the ship, when they last stood on the deck. */
	double floor = Double.NaN;
	/** Whether the feet and the eyes are on two sides of a portal in this tick. */
	boolean split;
	/** Where on the ship the middle of the body was after the last tick, from the lowest corner of the ship. */
	@Nullable Vec3 place;
	/** The same for the feet. */
	@Nullable Vec3 feet;
	@Nullable SubLevel placedOn;
	long placedAt;
	/** How far the ship goes in this tick, when it is in another level than the entity. */
	@Nullable Vec3 carry;
	/** The height of the eyes, from which Sable hangs the body. */
	float eyeHeight;
	/** True while the entity moves in the frame of the deck, and while that turns back into the level for a moment. */
	boolean onDeckAxes;
	boolean colliding;
	private final Quaterniond last = new Quaterniond();

	Footing(SubLevel ship, Vec3 shift) {
		this.ship = ship;
		this.shift = shift;
	}

	/** The turn from the frame of the ship to the axes of the level, which are the same on both sides of a portal. */
	Quaterniondc orientation(float partialTicks) {
		if (this.ship.isRemoved()) {
			return this.last;
		}
		if (!this.colliding && this.ship instanceof ClientSubLevel shown) {
			Pose3dc now = ((LevelPoseProviderExtension) shown.getLevel()).sable$getPose(shown);
			Pose3dc pose = now == shown.logicalPose() ? shown.renderPose(partialTicks) : now;
			return this.last.set(pose.orientation());
		}
		return this.ship.lastPose().orientation().slerp(this.ship.logicalPose().orientation(), partialTicks, this.last);
	}

	/** A place in the level of the entity, as one on the ship. A ship gets other storage behind a portal, so it counts from a corner. */
	Vec3 fromShip(Pose3dc pose, Vec3 at) {
		BoundingBox3ic box = this.ship.getPlot().getBoundingBox();
		Vector3d place = pose.transformPositionInverse(new Vector3d(at.x - this.shift.x, at.y - this.shift.y, at.z - this.shift.z));
		return new Vec3(place.x - box.minX(), place.y - box.minY(), place.z - box.minZ());
	}

	Vec3 onShip(Pose3dc pose, Vec3 place) {
		BoundingBox3ic box = this.ship.getPlot().getBoundingBox();
		Vector3d at = pose.transformPosition(new Vector3d(place.x + box.minX(), place.y + box.minY(), place.z + box.minZ()));
		return new Vec3(at.x + this.shift.x, at.y + this.shift.y, at.z + this.shift.z);
	}

	Vec3 toLevel(Quaterniondc orientation, Vec3 v) {
		Vector3d turned = orientation.transform(new Vector3d(v.x, v.y, v.z));
		return new Vec3(turned.x, turned.y, turned.z);
	}

	Vec3 toDeck(Quaterniondc orientation, Vec3 v) {
		Vector3d turned = orientation.transformInverse(new Vector3d(v.x, v.y, v.z));
		return new Vec3(turned.x, turned.y, turned.z);
	}
}
