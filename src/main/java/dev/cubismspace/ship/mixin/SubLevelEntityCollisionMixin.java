package dev.cubismspace.ship.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.cubismspace.ship.Crew;
import dev.ryanhcode.sable.ActiveSableCompanion;
import dev.ryanhcode.sable.api.math.LevelReusedVectors;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.mixinterface.EntityExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * For an entity that stands in a direction of its own, Sable hangs the box from the eyes, but goes on with the place of the feet
 * as if it were the place of the entity. The two are the same only for those who stand upright in the level, so the crew was moved
 * by up to twice its height in each tick. The first and the last method here give it the place of the entity.
 */
@Mixin(value = SubLevelEntityCollision.class, remap = false, priority = 1500)
public abstract class SubLevelEntityCollisionMixin {
	@WrapOperation(method = "collide", at = @At(value = "INVOKE", ordinal = 0,
		target = "Ldev/ryanhcode/sable/mixinterface/EntityExtension;sable$setPosSuperRaw(Lnet/minecraft/world/phys/Vec3;)V"))
	private static void cubismspace$placeOfFeet(EntityExtension extension, Vec3 feet, Operation<Void> original, @Local(argsOnly = true) Entity entity, @Local(argsOnly = true) LevelReusedVectors sink) {
		original.call(extension, Crew.orientation(entity, 0.0F) == null ? feet : Crew.placeOverFeet(entity, feet, sink.entityUpDirection));
	}

	/**
	 * In each part of a move, Sable turns the body with the ship about the eyes, and then takes the feet along with the deck. So the
	 * feet went twice, and the crew slid over a deck that turns. Without the height of the eyes the body turns about the feet.
	 */
	@WrapOperation(method = "collide", at = {
		@At(value = "INVOKE", ordinal = 1, target = "Lnet/minecraft/world/entity/Entity;getEyeHeight()F", remap = true),
		@At(value = "INVOKE", ordinal = 2, target = "Lnet/minecraft/world/entity/Entity;getEyeHeight()F", remap = true)
	}, require = 2)
	private static float cubismspace$turnAboutFeet(Entity entity, Operation<Float> original) {
		return 0.0F;
	}

	/** Sable asks only living things for the velocity that they have from a ship. */
	@ModifyVariable(method = "collide", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private static Vec3 cubismspace$goAlong(Vec3 velocity, @Local(argsOnly = true) Entity entity) {
		return Crew.carry(entity, velocity);
	}

	/** Called for the way that the ship carries the entity along, before and after the move. */
	@WrapOperation(method = "collide", at = @At(value = "INVOKE",
		target = "Ldev/ryanhcode/sable/ActiveSableCompanion;getFeetPos(Lnet/minecraft/world/entity/Entity;FLorg/joml/Quaterniondc;)Lorg/joml/Vector3d;"))
	private static Vector3d cubismspace$carriedPlace(ActiveSableCompanion helper, Entity entity, float down, Quaterniondc orientation, Operation<Vector3d> original) {
		return orientation == null ? original.call(helper, entity, down, null) : new Vector3d(entity.getX(), entity.getY(), entity.getZ());
	}

	/**
	 * After a portal, Immersive Portals keeps the old copy of a ship on the client until the new one can be drawn, and the old one
	 * stands still meanwhile. Whoever fell with the deck was held up by it. This runs around the hook of Immersive Portals.
	 */
	@WrapOperation(method = "collide", at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/ActiveSableCompanion;getAllIntersecting(Lnet/minecraft/world/level/Level;Ldev/ryanhcode/sable/companion/math/BoundingBox3dc;)Ljava/lang/Iterable;"))
	private static Iterable<SubLevel> cubismspace$leaveOldCopies(ActiveSableCompanion helper, Level level, BoundingBox3dc bounds, Operation<Iterable<SubLevel>> original) {
		List<SubLevel> ships = new ArrayList<>();
		original.call(helper, level, bounds).forEach(ships::add);
		SubLevelContainer here = SubLevelContainer.getContainer(level);
		ships.removeIf(ship -> ship.getLevel() != level && here != null && here.getSubLevel(ship.getUniqueId()) != null);
		return ships;
	}
}
