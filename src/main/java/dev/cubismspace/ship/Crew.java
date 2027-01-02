package dev.cubismspace.ship;

import dev.cubismspace.Space;
import dev.cubismspace.link.CubismLink;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LivingEntityMovementExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3f;

/**
 * The crew of a ship in space stands upright on its deck and is pulled to it, however the ship lies or turns. Sable can already
 * collide, move and draw an entity that stands in any direction, and asks a method that other mods are to fill for it. This says
 * who stands like that and adds the pull. The yaw and pitch of the crew are those on the ship.
 *
 * <p>The server and each client find out by themselves, and both go by the places of ships and entities.
 */
public final class Crew {
	/** A deck this far under the feet pulls. A jump is 1.25 blocks high. */
	private static final double REACH = 4.0;
	/** Who is this far from the box around a ship has left it. */
	private static final double LEFT = 3.0;
	/** How well the pull has to point to the deck for the crew to stand on it, and for those on it to stay, as a share of the full pull. */
	private static final double STAND = 0.5;
	private static final double STAY = 0.35;
	/** How much of the up of a level deck points up in the level, at least. */
	private static final double LEVEL = 0.9999;
	/** The ticks after a portal in which the deck does not pull yet, if the feet do not touch it before. */
	private static final int SETTLE = 10;
	/** The ticks for which a ship can be gone. */
	private static final int LOST = 20;
	/** How near a portal to look on its other side for ships that are halfway through, in blocks. */
	private static final double PORTAL_REACH = 256.0;
	/** Finds a level on a client, which can hold more than one with Immersive Portals. */
	private static java.util.function.Function<ResourceKey<Level>, Level> clientLevels = key -> null;
	/** Told how far the yaw and the pitch of the local player turned while its view stays. */
	private static LookTurned lookTurned = (player, yaw, pitch) -> {
	};

	private static SeatTurn seatTurn = (entity, partialTicks) -> null;
	private static long clientTicks = -1;

	public interface LookTurned {
		void turned(Player player, float yaw, float pitch);
	}

	public static void register(IEventBus gameBus) {
		gameBus.addListener((EntityTickEvent.Pre event) -> tick(event.getEntity()));
		gameBus.addListener((EntityTickEvent.Post event) -> afterTick(event.getEntity()));
		// Sable turns the look from the level into the frame of the ship when a player sits down. The look of the crew is in it already.
		gameBus.addListener(EventPriority.LOWEST, (EntityMountEvent event) -> {
			if (event.isMounting()) {
				release(event.getEntityMounting());
			} else {
				Quaternionf turn = frame(event.getEntityMounting(), 1.0F);
				Vector3f up = turn == null ? null : turn.transform(new Vector3f(0.0F, 1.0F, 0.0F));
				((Crewed) event.getEntityMounting()).cubismspace$setGotUp(up == null ? null : new Vec3(up));
			}
		});
		CubismLink.hold(Crew::frame, Crew::release);
	}

	/** How a seat on a ship turns the one who sits on it, or null for one on no ship. */
	public interface SeatTurn {
		@Nullable Quaternionf turn(Entity entity, float partialTicks);
	}

	public static void client(java.util.function.Function<ResourceKey<Level>, Level> levels, LookTurned turned, SeatTurn seats) {
		clientLevels = levels;
		lookTurned = turned;
		seatTurn = seats;
	}

	static double pull(Entity entity) {
		Footing footing = footing(entity);
		return footing == null ? -1.0 : Math.max(0.0, -footing.pull.y);
	}

	/** For Sable: how an entity stands. Null while it moves in the frame of the deck, where it stands as anywhere else. */
	public static @Nullable Quaterniondc orientation(Entity entity, float partialTicks) {
		Footing footing = footing(entity);
		return footing == null || footing.onDeckAxes || entity.isPassenger() ? null : footing.orientation(partialTicks);
	}

	/** For Cubism: the frame that it leaves alone. Sable turns the view of those who sit in a ship into it too. */
	private static @Nullable Quaternionf frame(Entity entity, float partialTicks) {
		Footing footing = footing(entity);
		if (footing != null) {
			return new Quaternionf(footing.orientation(partialTicks));
		}
		if (!entity.isPassenger() || planetPull(entity, entity.position()) == null) {
			return null;
		}
		if (entity.level().isClientSide) {
			return seatTurn.turn(entity, partialTicks);
		}
		SubLevel ship = Sable.HELPER.getVehicleSubLevel(entity);
		return ship == null ? null : new Quaternionf(ship.logicalPose().orientation());
	}

	private static @Nullable Footing footing(Entity entity) {
		return ((Crewed) entity).cubismspace$footing();
	}

	/** The pull of the planet at a place, up to 1 long, or null over a face, where everything is as in the game without space. */
	private static @Nullable Vec3 planetPull(Entity entity, Vec3 at) {
		Level level = entity.level();
		if (level.dimension() == Space.LEVEL) {
			return Vec3.ZERO;
		}
		CubismLink.Planet planet = level.dimension() == Level.OVERWORLD ? CubismLink.planet(level) : null;
		return planet == null ? null : planet.nearSpacePull(at);
	}

	private static void tick(Entity entity) {
		Footing footing = footing(entity);
		boolean able = entity instanceof LivingEntity || entity instanceof ItemEntity;
		if (footing == null && (!able || entity.isPassenger() || entity.isSpectator())) {
			return;
		}
		Vec3 up = ((Crewed) entity).cubismspace$gotUp();
		((Crewed) entity).cubismspace$setGotUp(null);
		if (up != null && footing == null && moves(entity)) {
			// Sable puts the feet of those who get up on the deck, with the body upright in the level. On a ship that lies over, that
			// is in the deck or behind it.
			shift(entity, up.subtract(0.0, 1.0, 0.0).scale(entity.getBbHeight() / 2.0));
		}
		Vec3 center = center(entity, footing);
		Vec3 planet = planetPull(entity, center);
		if (planet == null || entity.isPassenger() || entity.isSpectator() || !entity.isAlive()) {
			release(entity);
			return;
		}
		Footing next = find(entity, footing, center, planet);
		if (next != null) {
			if (footing == null) {
				stand(entity, next);
				footing = next;
			} else {
				footing.ship = next.ship;
				footing.shift = next.shift;
				footing.pull = next.pull;
			}
			footing.lost = 0;
			ride(entity, footing);
			// Vanilla counts every way down the level as a fall, such as a walk along a ship on its side.
			entity.resetFallDistance();
		} else if (footing != null && (footing.ship.isRemoved() || footing.ship.getLevel() != entity.level()) && footing.lost++ < LOST) {
			footing.pull = Vec3.ZERO;
		} else {
			release(entity);
		}
	}

	/**
	 * Immersive Portals lets an entity stand on the part of a ship that sticks out of a portal, while the ship is still in the
	 * other level. But Sable carries nobody along on such a ship, so this does.
	 */
	private static void ride(Entity entity, Footing footing) {
		// An entity that comes to a level which ticks later does so a second time, and has gone along with the ship already.
		boolean again = footing.placedAt == serverTick(entity);
		if (footing.place != null && (footing.carry != null || footing.level != entity.level() || footing.placedOn != footing.ship) && moves(entity)) {
			// A portal puts an entity where it was before the last step of the ship, which is a bit inside the deck.
			shift(entity, footing.onShip(again ? footing.ship.logicalPose() : footing.ship.lastPose(), footing.place).subtract(center(entity, footing)));
		}
		if (footing.level != entity.level()) {
			footing.level = entity.level();
			footing.arrived = entity.tickCount;
		}
		// In the first tick behind a portal there is no deck yet, as the feet are still before the portal. Pulled, a small item
		// sank into the deck, and went back and forth through the portal.
		if (footing.arrived >= 0) {
			if (entity.onGround() && entity.tickCount - footing.arrived > 2 || Math.abs(entity.tickCount - footing.arrived) > SETTLE) {
				footing.arrived = -1;
			} else {
				footing.pull = Vec3.ZERO;
			}
		}
		Vec3 center = center(entity, footing).subtract(footing.shift);
		Pose3dc from = again ? footing.ship.logicalPose() : footing.ship.lastPose();
		Vector3d at = from.transformPositionInverse(new Vector3d(center.x, center.y, center.z));
		footing.ship.logicalPose().transformPosition(at);
		Vec3 goes = new Vec3(at.x - center.x, at.y - center.y, at.z - center.z);
		footing.split = split(entity, footing, Vec3.ZERO) || split(entity, footing, goes);
		if (footing.ship.getLevel() == entity.level() && (Sable.HELPER.getTrackingSubLevel(entity) == footing.ship
			|| footing.carry == null && (footing.placedOn == null || footing.placedOn == footing.ship))) {
			// Once all of the ship is through, Sable knows it again when the feet touch it.
			footing.carry = null;
			return;
		}
		footing.carry = goes;
		if (entity instanceof ItemEntity) {
			// An item that lies on the ground does not move at all in most ticks.
			entity.setOnGround(false);
		}
		if (entity instanceof LivingEntityMovementExtension living) {
			living.sable$getInheritedVelocity().set(footing.carry.x, footing.carry.y, footing.carry.z);
		}
	}

	/**
	 * Whether an entity has its feet on one side of a portal and its eyes on the other. The eyes say in which level it is. The deck
	 * under its feet is in the other one, where nothing collides with them.
	 */
	private static boolean split(Entity entity, Footing footing, Vec3 by) {
		Level home = home(entity.level());
		CubismLink.Planet planet = home == null ? null : CubismLink.planet(home);
		if (planet == null) {
			return false;
		}
		Vector3d feet = feet(entity, 0.0F, footing.orientation(1.0F));
		Vec3 eyes = entity.getEyePosition().add(by);
		Vec3 low = new Vec3(feet.x, feet.y, feet.z).add(by);
		if (home == entity.level()) {
			low = planet.fromCenter(low);
			eyes = planet.fromCenter(eyes);
		}
		return low != null && eyes != null && planet.portals().holds(low.x, low.y, low.z) != planet.portals().holds(eyes.x, eyes.y, eyes.z);
	}

	/** Whether the ship of an entity can touch two portals at once, at an edge of their cube. */
	private static boolean twoPortals(Entity entity, Footing footing) {
		Level home = home(entity.level());
		CubismLink.Planet planet = home == null ? null : CubismLink.planet(home);
		Vec3 at = center(entity, footing);
		at = planet == null || home != entity.level() ? at : planet.fromCenter(at);
		if (planet == null || at == null) {
			return false;
		}
		BoundingBox3ic box = footing.ship.getPlot().getBoundingBox();
		double reach = box.maxX() - box.minX() + box.maxY() - box.minY() + box.maxZ() - box.minZ() + 3.0;
		int near = 0;
		for (Direction.Axis axis : Direction.Axis.values()) {
			if (Math.abs(Math.abs(at.get(axis)) - planet.portals().half()) < reach) {
				near++;
			}
		}
		return near > 1;
	}

	private static @Nullable Level home(Level level) {
		return level.dimension() == Space.LEVEL ? level(level, Level.OVERWORLD) : level;
	}

	private static void afterTick(Entity entity) {
		Footing footing = footing(entity);
		if (footing != null) {
			// A player can go through a portal in the middle of its tick, and has no footing behind it until the next one.
			boolean there = !footing.ship.isRemoved() && footing.level == entity.level();
			footing.place = there ? footing.fromShip(footing.ship.logicalPose(), center(entity, footing)) : null;
			if (there) {
				keepUp(entity, footing);
				footing.feet = footing.place.subtract(0.0, entity.getBbHeight() / 2.0, 0.0);
			}
			footing.placedOn = footing.ship;
			footing.placedAt = serverTick(entity);
		}
	}

	/**
	 * Holds up those who stand on a ship that is partly in the other level, at the height where they last stood on it. Nothing
	 * collides with the feet of one who has them through a portal and the eyes not. And where two portals meet, Immersive Portals
	 * leaves out the deck around those who touch both.
	 */
	private static void keepUp(Entity entity, Footing footing) {
		double feet = footing.place.y - entity.getBbHeight() / 2.0;
		boolean apart = footing.split || footing.ship.getLevel() != entity.level() || split(entity, footing, Vec3.ZERO) || twoPortals(entity, footing);
		if (entity.onGround() && !(apart && feet < footing.floor)) {
			footing.floor = feet;
			return;
		}
		if (!apart || !(feet <= footing.floor + 1.0E-3) || feet < footing.floor - 1.0 || !moves(entity)) {
			return;
		}
		BoundingBox3ic box = footing.ship.getPlot().getBoundingBox();
		Vec3 deck = new Vec3(footing.place.x + box.minX(), footing.floor + box.minY(), footing.place.z + box.minZ());
		BlockPos pos = BlockPos.containing(deck.x, deck.y - 0.01, deck.z);
		VoxelShape shape = footing.ship.getLevel().getBlockState(pos).getCollisionShape(footing.ship.getLevel(), pos);
		if (shape.isEmpty() || pos.getY() + shape.max(Direction.Axis.Y) < deck.y - 0.01) {
			return;
		}
		Quaterniondc turn = footing.orientation(1.0F);
		entity.setPos(entity.position().add(footing.toLevel(turn, new Vec3(0.0, footing.floor - feet, 0.0))));
		footing.place = new Vec3(footing.place.x, footing.place.y + footing.floor - feet, footing.place.z);
		Vec3 velocity = footing.toDeck(turn, entity.getDeltaMovement());
		entity.setDeltaMovement(footing.toLevel(turn, new Vec3(velocity.x, Math.max(0.0, velocity.y), velocity.z)));
		entity.setOnGround(true);
	}

	/** The number of the tick of the server, or one that is never the same twice on a client, where no entity ticks twice. */
	private static long serverTick(Entity entity) {
		return entity.getServer() == null ? clientTicks-- : entity.getServer().getTickCount();
	}

	/** For Sable: the way that an entity goes along with a ship which Sable does not know that it stands on. */
	public static Vec3 carry(Entity entity, Vec3 own) {
		Footing footing = footing(entity);
		return footing == null || footing.carry == null || entity instanceof LivingEntity ? own : footing.carry;
	}

	/**
	 * Whether a player has room on the ship to stand or to sneak, or null if it is not one of the crew. Sable holds an upright box
	 * against the ship. On a deck that is turned, the player went down to crawl for a moment, or could not sneak.
	 */
	public static @Nullable Boolean fits(Player player, Pose pose) {
		Footing footing = footing(player);
		if (footing == null || footing.feet == null || footing.ship.isRemoved()) {
			return null;
		}
		BoundingBox3ic box = footing.ship.getPlot().getBoundingBox();
		EntityDimensions size = player.getDimensions(pose);
		Vec3 feet = footing.feet.add(box.minX(), box.minY(), box.minZ());
		// The feet are in the deck by a hair at times.
		VoxelShape body = Shapes.create(size.makeBoundingBox(feet).deflate(0.01));
		Level level = footing.ship.getLevel();
		AABB around = body.bounds();
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(around.minX, around.minY - 1.0, around.minZ), BlockPos.containing(around.maxX, around.maxY, around.maxZ))) {
			VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
			if (!shape.isEmpty() && Shapes.joinIsNotEmpty(shape.move(pos.getX(), pos.getY(), pos.getZ()), body, BooleanOp.AND)) {
				return false;
			}
		}
		return true;
	}

	/** The ship that an entity stands on, or null. The one it stood on before comes first, but after one that its feet touch. */
	private static @Nullable Footing find(Entity entity, @Nullable Footing now, Vec3 center, Vec3 planet) {
		SubLevel under = Sable.HELPER.getTrackingSubLevel(entity);
		if (under != null && under.getLevel() == entity.level()) {
			Footing found = stands(now, under, Vec3.ZERO, center, planet);
			if (found != null) {
				return found;
			}
		}
		if (now != null && now.ship.getLevel() == entity.level()) {
			Footing found = stands(now, now.ship, Vec3.ZERO, center, planet);
			if (found != null) {
				return found;
			}
		}
		Footing found = around(now, entity.level(), Vec3.ZERO, center, planet);
		if (found != null) {
			return found;
		}
		// A ship on its way through a portal stays in the level that it came from until all of it is through.
		Level home = home(entity.level());
		CubismLink.Planet around = home == null ? null : CubismLink.planet(home);
		if (around == null) {
			return null;
		}
		boolean inSpace = home != entity.level();
		Vec3 here = inSpace ? center : around.fromCenter(center);
		if (here == null || Math.abs(Math.max(Math.abs(here.x), Math.max(Math.abs(here.y), Math.abs(here.z))) - around.portals().half()) > PORTAL_REACH) {
			return null;
		}
		Level behind = inSpace ? home : level(entity.level(), Space.LEVEL);
		Vec3 there = inSpace ? around.stored(center) : here;
		return behind == null ? null : around(now, behind, center.subtract(there), center, planet);
	}

	private static @Nullable Level level(Level from, ResourceKey<Level> key) {
		if (from.isClientSide) {
			return clientLevels.apply(key);
		}
		var server = ServerLifecycleHooks.getCurrentServer();
		return server == null ? null : server.getLevel(key);
	}

	private static @Nullable Footing around(@Nullable Footing now, Level level, Vec3 shift, Vec3 center, Vec3 planet) {
		AABB near = AABB.ofSize(center.subtract(shift), 2.0 * REACH, 2.0 * REACH, 2.0 * REACH);
		for (SubLevel ship : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(near))) {
			// On a cube Cubism adds the ships of the next face.
			Footing found = ship.getLevel() == level ? stands(now, ship, shift, center, planet) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** How an entity stands on this ship, or null if it does not. */
	private static @Nullable Footing stands(@Nullable Footing now, SubLevel ship, Vec3 shift, Vec3 center, Vec3 planet) {
		if (ship.isRemoved()) {
			return null;
		}
		boolean stays = now != null && now.ship.getUniqueId().equals(ship.getUniqueId());
		Pose3dc pose = ship.logicalPose();
		Vector3d at = pose.transformPositionInverse(new Vector3d(center.x - shift.x, center.y - shift.y, center.z - shift.z));
		BoundingBox3ic box = ship.getPlot().getBoundingBox();
		double margin = stays ? LEFT : 0.5;
		if (at.x < box.minX() - margin || at.x > box.maxX() + 1.0 + margin || at.z < box.minZ() - margin || at.z > box.maxZ() + 1.0 + margin
			|| at.y < box.minY() - margin || at.y > box.maxY() + 1.0 + (stays ? REACH + LEFT : REACH)) {
			return null;
		}
		Footing footing = new Footing(ship, shift);
		Vec3 pull = footing.toDeck(pose.orientation(), planet).add(0.0, planet.length() - 1.0, 0.0);
		if (-pull.y < (stays ? STAY : STAND) || !stays && !deckUnder(ship.getLevel(), at, box)) {
			return null;
		}
		footing.pull = pull;
		return footing;
	}

	private static boolean deckUnder(Level level, Vector3d at, BoundingBox3ic box) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int top = Math.min(Mth.floor(at.y), box.maxY());
		for (int y = top; y >= Math.max(Mth.floor(at.y - REACH), box.minY()); y--) {
			pos.set(Mth.floor(at.x), y, Mth.floor(at.z));
			if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
				return true;
			}
		}
		return false;
	}

	/** The middle of the body, which stays where it is when an entity gets its footing or loses it. */
	static Vec3 center(Entity entity, @Nullable Footing footing) {
		double half = entity.getBbHeight() / 2.0;
		Vec3 position = entity.position();
		if (footing == null) {
			return position.add(0.0, half, 0.0);
		}
		Vec3 up = footing.toLevel(footing.orientation(1.0F), new Vec3(0.0, 1.0, 0.0));
		return position.add(0.0, entity.getEyeHeight(), 0.0).subtract(up.scale(entity.getEyeHeight() - half));
	}

	/** The place of an entity whose feet are here, as {@link #center} tells how it stands. */
	public static Vec3 placeOverFeet(Entity entity, Vec3 feet, Vector3dc up) {
		double eyes = entity.getEyeHeight();
		return feet.add(up.x() * eyes, (up.y() - 1.0) * eyes, up.z() * eyes);
	}

	public static Vector3d feet(Entity entity, float below, Quaterniondc orientation) {
		double eyes = entity.getEyeHeight();
		return orientation.transform(new Vector3d(0.0, -eyes - below, 0.0)).add(entity.getX(), entity.getY() + eyes, entity.getZ());
	}

	/** True on the side that moves this entity. The other side gets its place and its look from there. */
	private static boolean moves(Entity entity) {
		if (entity instanceof Player player) {
			return player.isLocalPlayer();
		}
		return !entity.level().isClientSide || !(entity instanceof LivingEntity);
	}

	private static void stand(Entity entity, Footing footing) {
		footing.eyeHeight = entity.getEyeHeight();
		footing.level = entity.level();
		if (moves(entity)) {
			Quaterniondc turn = footing.orientation(1.0F);
			Vec3 before = center(entity, null);
			shift(entity, before.subtract(center(entity, footing)));
			look(entity, new Quaterniond(turn).conjugate());
		}
		((Crewed) entity).cubismspace$setFooting(footing);
	}

	/** Lets one of the crew go. It looks and floats on as before. */
	static void release(Entity entity) {
		Footing footing = footing(entity);
		if (footing == null) {
			return;
		}
		((Crewed) entity).cubismspace$setFooting(null);
		if (moves(entity)) {
			shift(entity, center(entity, footing).subtract(center(entity, null)));
			look(entity, footing.orientation(1.0F));
		}
	}

	/** Sable hangs the body from the eyes. So when they come down, such as to sneak, the feet would leave the deck of a ship on its side. */
	public static void resized(Entity entity) {
		Footing footing = footing(entity);
		if (footing == null || footing.eyeHeight == entity.getEyeHeight()) {
			return;
		}
		if (moves(entity)) {
			Vec3 up = footing.toLevel(footing.orientation(1.0F), new Vec3(0.0, 1.0, 0.0));
			shift(entity, new Vec3(0.0, 1.0, 0.0).subtract(up).scale(footing.eyeHeight - entity.getEyeHeight()));
		}
		footing.eyeHeight = entity.getEyeHeight();
	}

	private static void shift(Entity entity, Vec3 by) {
		entity.setPos(entity.position().add(by));
		entity.xo += by.x;
		entity.yo += by.y;
		entity.zo += by.z;
		entity.xOld += by.x;
		entity.yOld += by.y;
		entity.zOld += by.z;
	}

	private static void look(Entity entity, Quaterniondc turn) {
		float yaw = entity.getYRot();
		float pitch = entity.getXRot();
		float[] now = turned(turn, yaw, pitch);
		float[] last = turned(turn, entity.yRotO, entity.xRotO);
		entity.setYRot(now[0]);
		entity.setXRot(now[1]);
		entity.yRotO = now[0] + Mth.wrapDegrees(last[0] - now[0]);
		entity.xRotO = last[1];
		float change = now[0] - yaw;
		if (entity instanceof LivingEntity living) {
			living.yBodyRot += change;
			living.yBodyRotO += change;
			living.yHeadRot += change;
			living.yHeadRotO += change;
		}
		if (entity instanceof Player player && player.isLocalPlayer()) {
			lookTurned.turned(player, change, now[1] - pitch);
		}
	}

	private static float[] turned(Quaterniondc turn, float yaw, float pitch) {
		Vec3 look = Vec3.directionFromRotation(pitch, yaw);
		Vector3d to = turn.transform(new Vector3d(look.x, look.y, look.z));
		// A look straight up or down has no yaw of its own.
		float turnedYaw = to.x * to.x + to.z * to.z < 1.0E-6 ? yaw : (float) Math.toDegrees(Math.atan2(-to.x, to.z));
		return new float[] {turnedYaw, (float) Math.toDegrees(Math.asin(Mth.clamp(-to.y, -1.0, 1.0)))};
	}

	/**
	 * Runs the part of a tick that pulls an entity and slows it down. Vanilla does both along the axes of the level, so the
	 * velocity is in the frame of the deck while it runs.
	 */
	public static void onDeckAxes(Entity entity, Runnable travel) {
		Footing footing = footing(entity);
		if (footing == null || footing.onDeckAxes || entity.isPassenger()) {
			travel.run();
			return;
		}
		Quaterniond turn = new Quaterniond(footing.orientation(1.0F));
		entity.setDeltaMovement(footing.toDeck(turn, entity.getDeltaMovement()));
		footing.onDeckAxes = true;
		try {
			travel.run();
		} finally {
			footing.onDeckAxes = false;
			Vec3 velocity = entity.getDeltaMovement();
			// On the deck the shoes hold, as on a slope of the ground.
			if (!entity.onGround() && !entity.isNoGravity() && !(entity instanceof Player player && player.getAbilities().flying)) {
				double gravity = gravity(entity);
				velocity = velocity.add(footing.pull.x * gravity, 0.0, footing.pull.z * gravity);
			}
			entity.setDeltaMovement(footing.toLevel(turn, velocity));
		}
	}

	private static double gravity(Entity entity) {
		double down = pull(entity);
		return down <= 0.0 ? 0.0 : entity.getGravity() / down;
	}

	/** A move collides in the level, with the body as it stands on the ship. */
	public static void move(Entity entity, Vec3 by, Consumer<Vec3> move) {
		Footing footing = footing(entity);
		if (footing == null) {
			move.accept(by);
			return;
		}
		boolean onDeckAxes = footing.onDeckAxes;
		Quaterniond turn = new Quaterniond(footing.orientation(1.0F));
		footing.onDeckAxes = false;
		footing.colliding = true;
		if (onDeckAxes) {
			entity.setDeltaMovement(footing.toLevel(turn, entity.getDeltaMovement()));
		}
		try {
			move.accept(onDeckAxes ? footing.toLevel(turn, by) : by);
		} finally {
			Vec3 velocity = footing.toDeck(turn, entity.getDeltaMovement());
			if (entity.onGround() && velocity.y < 0.0 && turn.positiveY(new Vector3d()).y < LEVEL || entity.verticalCollision && !entity.verticalCollisionBelow && velocity.y > 0.0) {
				// Vanilla stops a fall only along the axis of the level. Else the block under the feet has done it already.
				velocity = new Vec3(velocity.x, 0.0, velocity.z);
			}
			entity.setDeltaMovement(onDeckAxes ? velocity : footing.toLevel(turn, velocity));
			footing.colliding = false;
			footing.onDeckAxes = onDeckAxes;
		}
	}

	private Crew() {
	}
}
