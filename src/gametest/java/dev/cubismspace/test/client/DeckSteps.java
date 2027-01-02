package dev.cubismspace.test.client;

import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import static dev.cubismspace.test.client.SpaceVisit.LOGGER;
import static dev.cubismspace.test.client.SpaceVisit.check;
import static dev.cubismspace.test.client.SpaceVisit.command;
import static dev.cubismspace.test.client.SpaceVisit.shot;

import dev.cubismspace.Space;
import dev.cubismspace.link.CubismLink;
import dev.cubismspace.test.CrewTests;
import dev.cubismspace.test.ShipTests;
import dev.cubismspace.test.client.SpaceVisit.Step;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import qouteall.imm_ptl.core.ClientWorldLoader;

/**
 * A survival player on the deck of a ship: on a level one, on one on its side and on one that turns, and on ships that go through
 * the portals. Each frame is measured from the ship: where the eye is, and where the head of the camera points. For a cube of 24
 * chunks in a world of a single player.
 */
final class DeckSteps {
	private static final double PORTAL = 915.0;
	private static final int HALF = 5;

	private record Scene(String name, Vec3 way, Quaterniond turn, Vector3d spin) {
		private boolean seated() {
			return this.name.startsWith("seat");
		}

		private int half() {
			return this.name.startsWith("blocks_") ? Integer.parseInt(this.name.substring(7)) : HALF;
		}
	}

	private static final List<Scene> SCENES = List.of(
		new Scene("level", Vec3.ZERO, new Quaterniond(), new Vector3d()),
		new Scene("side", Vec3.ZERO, new Quaterniond().rotateZ(-Math.PI / 2.0), new Vector3d()),
		new Scene("turning", Vec3.ZERO, new Quaterniond().rotateX(0.6), new Vector3d(0.15, 0.3, 0.1)),
		new Scene("up", new Vec3(0, 1, 0), new Quaterniond(), new Vector3d()),
		new Scene("east", new Vec3(1, 0, 0), new Quaterniond().rotateZ(-Math.PI / 2.0), new Vector3d()),
		new Scene("down", new Vec3(0, -1, 0), new Quaterniond().rotateX(Math.PI), new Vector3d()),
		// Sideways through the portal, so that the deck is cut across.
		new Scene("across", new Vec3(1, 0, 0), new Quaterniond().rotateY(0.4), new Vector3d()),
		new Scene("edge", new Vec3(1, 1, 0), new Quaterniond().rotateZ(-Math.PI / 4.0), new Vector3d()),
		// Ships of 225, 2025 and 10,201 blocks, for the longest tick and frame.
		new Scene("blocks_7", new Vec3(0, 1, 0), new Quaterniond(), new Vector3d()),
		new Scene("blocks_22", new Vec3(0, 1, 0), new Quaterniond(), new Vector3d()),
		new Scene("blocks_50", new Vec3(0, 1, 0), new Quaterniond(), new Vector3d()),
		new Scene("seat_up", new Vec3(0, 1, 0), new Quaterniond(), new Vector3d()),
		new Scene("seat_east", new Vec3(1, 0, 0), new Quaterniond().rotateZ(-Math.PI / 2.0), new Vector3d()),
		new Scene("seat_down", new Vec3(0, -1, 0), new Quaterniond().rotateX(Math.PI), new Vector3d()),
		new Scene("seat_turning", new Vec3(1, 0, 0), new Quaterniond().rotateX(0.5), new Vector3d(0.15, 0.3, 0.1))
	);

	private static boolean measuring;
	private static long frameBegan;
	private static long longestFrame;
	private static long tickBegan;
	private static volatile long longestTick;
	private static boolean seated;
	private static String scene = "";
	private static Vec3 lastEye;
	private static final Quaternionf LAST_TURN = new Quaternionf();
	private static Level lastLevel;
	private static int frames;
	private static int crossings;
	private static double mostStep;
	private static double mostTurn;
	private static double least;
	private static double most;
	private static Vec3 begun;
	private static int shots;

	static List<Step> steps() {
		NeoForge.EVENT_BUS.addListener(DeckSteps::onFrame);
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre event) -> tickBegan = System.nanoTime());
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> longestTick = Math.max(longestTick, System.nanoTime() - tickBegan));
		// How Immersive Portals hands over a ship shows why one jumps.
		org.apache.logging.log4j.core.config.Configurator.setLevel("qouteall.imm_ptl.core.compat.sable_straddle.client.IPStraddleHandoffLatch", org.apache.logging.log4j.Level.DEBUG);
		PortalSteps.falls = true;
		List<Step> steps = new ArrayList<>();
		steps.add(new Step(100, "ready", mc -> {
			mc.options.hideGui = true;
			mc.options.bobView().set(false);
			command(mc, "gamemode creative");
			command(mc, "weather clear");
			command(mc, "time set 6000");
			command(mc, "item replace entity @s weapon.mainhand with minecraft:gold_block 64");
		}));
		String only = System.getProperty("cubismspace.visit.face");
		for (Scene at : SCENES) {
			if (only == null || only.equals(at.name)) {
				add(steps, at);
			}
		}
		steps.add(new Step(20, "end", Minecraft::stop));
		return steps;
	}

	private static void add(List<Step> steps, Scene at) {
		boolean goes = !at.way.equals(Vec3.ZERO);
		Vec3 middle = goes ? at.way.scale(PORTAL - 12.0 / at.way.length()) : new Vec3(1400.0, 100.0, 0.0);
		steps.add(new Step(5, "to " + at.name, mc -> {
			scene = at.name;
			mc.player.getAbilities().flying = true;
			command(mc, String.format(Locale.ROOT, "execute in %s run tp @s %.1f %.1f %.1f 0 0", goes ? "minecraft:overworld" : "cubismspace:space", middle.x, middle.y + 20.0, middle.z));
		}));
		steps.add(new Step(60, "the ship", mc -> server(mc, server -> {
			ServerLevel level = goes ? server.overworld() : server.getLevel(Space.LEVEL);
			server.getAllLevels().forEach(CrewTests::clear);
			Vec3 place = goes ? CubismLink.planet(level).stored(middle) : middle;
			ServerSubLevel ship = ShipTests.plate(level, place, at.half());
			// Something to see the turn of the view by. The plot of a ship holds its blocks.
			BlockPos corner = new BlockPos(ship.getPlot().getBoundingBox().minX(), ship.getPlot().getBoundingBox().maxY() + 1, ship.getPlot().getBoundingBox().minZ());
			for (int i = 0; i <= 2 * at.half(); i++) {
				level.setBlock(corner.offset(i, 0, 2 * at.half()), Blocks.RED_WOOL.defaultBlockState(), 3);
				level.setBlock(corner.offset(0, 0, i), Blocks.BLUE_WOOL.defaultBlockState(), 3);
			}
			level.setBlock(corner.offset(at.half(), 1, 2 * at.half()), Blocks.GLOWSTONE.defaultBlockState(), 3);
			SubLevelPhysicsSystem.require(level).getPipeline().teleport(ship, new Vector3d(place.x, place.y, place.z), at.turn);
			SubLevelPhysicsSystem.require(level).getPipeline().resetVelocity(ship);
		})));
		steps.add(new Step(20, "over the deck", mc -> {
			command(mc, "gamemode survival");
			server(mc, server -> {
				ServerLevel level = goes ? server.overworld() : server.getLevel(Space.LEVEL);
				ServerSubLevel ship = ShipTests.ships(level).getFirst();
				Vector3d over = onShip(ship, new Vec3(0.5, 2.0, -2.5));
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				player.teleportTo(level, over.x, over.y - 0.9, over.z, 0.0F, 20.0F);
				if (at.seated()) {
					var box = ship.getPlot().getBoundingBox();
					BlockPos seat = new BlockPos(box.minX() + 5, box.minY() + 1, box.minZ() + 3);
					level.setBlock(seat, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:white_seat")).defaultBlockState(), 3);
					SeatBlock.sitDown(level, seat, player);
				}
			});
		}));
		steps.add(new Step(40, "on deck", mc -> {
			SubLevel ship = ship(mc);
			check(at.seated() ? mc.player.isPassenger() : mc.player.onGround() && Sable.HELPER.getTrackingSubLevel(mc.player) == ship, (at.seated() ? "sits" : "stands") + " on the deck at " + CrewTests.feet(ship, mc.player));
			mc.player.setYRot(0.0F);
			mc.player.setXRot(20.0F);
			if (at.spin.length() > 0.0) {
				server(mc, server -> {
					ServerLevel level = goes ? server.overworld() : server.getLevel(Space.LEVEL);
					SubLevelPhysicsSystem.require(level).getPipeline().addLinearAndAngularVelocity(ShipTests.ships(level).getFirst(), new Vector3d(), at.spin);
				});
			}
		}));
		steps.add(new Step(10, "measure", mc -> {
			shot(mc, "d_" + at.name + "_stand");
			seated = at.seated();
			begin(mc);
		}));
		if (goes) {
			Vec3 speed = at.way.normalize().scale(6.0);
			steps.add(new Step(40, "out", mc -> {
				times("at rest");
				fly(mc, speed);
			}));
			steps.add(new Step(130, mc -> out(mc, at.way) > PORTAL + 6.0, "outside", mc -> {
				times("out");
				check(mc.level.dimension() == Space.LEVEL, "in space at " + feet(mc));
				shot(mc, "d_" + at.name + "_space");
				fly(mc, speed.reverse());
			}));
			steps.add(new Step(130, mc -> out(mc, at.way) < PORTAL - 6.0, "inside", mc -> {
				times("back");
				check(mc.level.dimension() == Level.OVERWORLD, "at home at " + feet(mc));
				fly(mc, Vec3.ZERO);
			}));
		}
		if (at.seated()) {
			steps.add(new Step(40, "result", mc -> {
				result(mc, at, 2);
				check(mc.player.isPassenger(), "still sits, on " + mc.player.getVehicle());
				mc.options.keyShift.setDown(true);
			}));
			steps.add(new Step(5, "off", mc -> mc.options.keyShift.setDown(false)));
			steps.add(new Step(30, "stands up", mc -> check(!mc.player.isPassenger() && mc.player.onGround(), "stood up at " + feet(mc))));
			return;
		}
		if (at.name.startsWith("blocks")) {
			steps.add(new Step(20, "result", mc -> result(mc, at, 2)));
			return;
		}
		steps.add(new Step(goes ? 20 : 100, "result", mc -> {
			result(mc, at, goes ? 2 : 0);
			mc.options.keyUp.setDown(true);
		}));
		steps.add(new Step(20, "walk", mc -> {
			mc.options.keyUp.setDown(false);
			Vec3 feet = feet(mc);
			check(feet.z - begun.z > 3.0 && Math.abs(feet.x - begun.x) < 0.3 && Math.abs(feet.y) < 0.1, "walked ahead from " + begun + " to " + feet);
			begin(mc);
		}));
		steps.add(new Step(10, "jump", mc -> {
			mc.options.keyJump.setDown(true);
		}));
		steps.add(new Step(2, "jumping", mc -> mc.options.keyJump.setDown(false)));
		steps.add(new Step(4, "up", mc -> {
			double height = feet(mc).y;
			check(height > 0.9 && height < 1.4, "jumped " + height);
		}));
		steps.add(new Step(20, "down", mc -> {
			check(mc.player.onGround() && Math.abs(feet(mc).y) < 0.05, "landed at " + feet(mc));
			mc.options.keyShift.setDown(true);
		}));
		steps.add(new Step(10, "sneak", mc -> {
			check(mc.player.isCrouching() && Math.abs(feet(mc).y) < 0.05, "sneaks at " + feet(mc) + " as " + mc.player.getPose() + ", keys " + mc.player.input.shiftKeyDown + ", flies " + mc.player.getAbilities().flying + ", ground " + mc.player.onGround() + ", server " + mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst().getPose());
			mc.options.keyShift.setDown(false);
			mc.player.setXRot(60.0F);
			mc.player.setYRot(180.0F);
		}));
		steps.add(new Step(10, "build", mc -> {
			check(mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP, "looks at the deck: " + describe(mc.hitResult));
			if (mc.hitResult instanceof BlockHitResult hit) {
				mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
				built = hit.getBlockPos().relative(hit.getDirection());
			}
		}));
		steps.add(new Step(20, "built", mc -> {
			if (mc.level.dimension() == Space.LEVEL) {
				check(mc.level.getBlockState(built).is(Blocks.GOLD_BLOCK), "built on deck: " + mc.level.getBlockState(built));
			} else {
				// Cubism lets nobody place a block outside the faces, and the blocks of a ship are stored there.
				LOGGER.info("VISIT known: nothing can be built on a ship over a cube, {}", mc.level.getBlockState(built));
			}
			shot(mc, "d_" + at.name + "_built");
			mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
			mc.player.setXRot(20.0F);
		}));
		steps.add(new Step(10, "from outside", mc -> {
			shot(mc, "d_" + at.name + "_third");
			mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
			mc.player.setYRot(-90.0F);
			mc.options.keyUp.setDown(true);
			mc.options.keyJump.setDown(true);
			mc.options.keySprint.setDown(true);
		}));
		steps.add(new Step(40, "off the rail", mc -> {
			mc.options.keyUp.setDown(false);
			mc.options.keyJump.setDown(false);
			mc.options.keySprint.setDown(false);
			check(Sable.HELPER.getTrackingSubLevel(mc.player) == null, "left the ship at " + feet(mc));
			shot(mc, "d_" + at.name + "_left");
		}));
		steps.add(new Step(20, "floats", mc -> {
			check(mc.player.getDeltaMovement().length() < 0.8, "floats at " + feet(mc) + " with " + mc.player.getDeltaMovement());
			measuring = false;
			command(mc, "gamemode creative");
		}));
	}

	private static BlockPos built = BlockPos.ZERO;

	private static String describe(HitResult hit) {
		return hit instanceof BlockHitResult block ? block.getType() + " " + block.getBlockPos() + " " + block.getDirection() : String.valueOf(hit);
	}

	private static void result(Minecraft mc, Scene at, int portals) {
		LOGGER.info("VISIT RESULT {}: {} crossings in {} frames, largest jump {} blocks, largest turn {} degrees, eye {} to {} over the deck", at.name, crossings, frames, mostStep, mostTurn, least, most);
		check(crossings == portals && mostStep < 0.1 && mostTurn < 1.0, "on the ship, nothing moved over " + at.name);
		check(seated ? most - least < 0.05 : Math.abs(least - 1.62) < 0.1 && Math.abs(most - 1.62) < 0.1, "both eyes over the deck");
		measuring = false;
		begun = feet(mc);
	}

	private static void times(String part) {
		LOGGER.info("VISIT TIME {} {}: longest tick {} ms, longest frame {} ms", scene, part, longestTick / 1_000_000, longestFrame / 1_000_000);
		longestTick = 0;
		longestFrame = 0;
	}

	private static void begin(Minecraft mc) {
		times("before");
		lastEye = null;
		frames = 0;
		crossings = 0;
		mostStep = 0.0;
		mostTurn = 0.0;
		least = Double.MAX_VALUE;
		most = -Double.MAX_VALUE;
		measuring = true;
	}

	static void fly(Minecraft mc, Vec3 speed) {
		server(mc, server -> {
			for (ServerLevel level : server.getAllLevels()) {
				ShipTests.ships(level).forEach(ship -> ShipTests.push(level, ship, speed));
			}
		});
	}

	static void server(Minecraft mc, java.util.function.Consumer<net.minecraft.server.MinecraftServer> action) {
		var server = mc.getSingleplayerServer();
		server.execute(() -> action.accept(server));
	}

	/** The ship, which can be in the other level for some time. */
	private static SubLevel ship(Minecraft mc) {
		for (Level level : List.of(mc.level, other(mc))) {
			for (SubLevel ship : SubLevelContainer.getContainer(level).getAllSubLevels()) {
				if (!ship.isRemoved()) {
					return ship;
				}
			}
		}
		throw new IllegalStateException("no ship");
	}

	/** Where the feet are on the ship, also while that is in the other level. */
	private static Vec3 feet(Minecraft mc) {
		SubLevel ship = ship(mc);
		Vec3 feet = CrewTests.feet(ship, mc.player);
		if (ship.getLevel() == mc.level) {
			return feet;
		}
		Vec3 here = mc.player.position();
		Vec3 there = mc.level.dimension() == Space.LEVEL ? CubismLink.planet(ship.getLevel()).stored(here) : CubismLink.planet(mc.level).fromCenter(here);
		Vector3d by = ship.logicalPose().orientation().transformInverse(new Vector3d(there.x - here.x, there.y - here.y, there.z - here.z));
		return feet.add(by.x, by.y, by.z);
	}

	private static Level other(Minecraft mc) {
		Level other = ClientWorldLoader.getOptionalWorld(mc.level.dimension() == Space.LEVEL ? Level.OVERWORLD : Space.LEVEL);
		return other == null ? mc.level : other;
	}

	private static double out(Minecraft mc, Vec3 way) {
		Vec3 at = mc.level.dimension() == Space.LEVEL ? mc.player.position() : CubismLink.planet(mc.level).fromCenter(mc.player.position());
		if (at == null) {
			LOGGER.info("VISIT nowhere at {} in {}", mc.player.position(), mc.level.dimension().location());
			return PORTAL;
		}
		return at.dot(way) / way.dot(way);
	}

	private static Vector3d onShip(SubLevel ship, Vec3 overDeck) {
		var box = ship.getPlot().getBoundingBox();
		return ship.logicalPose().transformPosition(new Vector3d((box.minX() + box.maxX() + 1) / 2.0 + overDeck.x, box.minY() + 1.0 + overDeck.y, (box.minZ() + box.maxZ() + 1) / 2.0 + overDeck.z));
	}

	/** What the player sees of the ship: the place and the turn of the camera in the axes of the ship. */
	private static void onFrame(RenderFrameEvent.Post event) {
		long now = System.nanoTime();
		if (measuring && frameBegan != 0) {
			longestFrame = Math.max(longestFrame, now - frameBegan);
		}
		frameBegan = now;
		Minecraft mc = Minecraft.getInstance();
		if (!measuring || mc.level == null || mc.player == null) {
			return;
		}
		ClientSubLevel ship;
		try {
			ship = (ClientSubLevel) ship(mc);
		} catch (IllegalStateException e) {
			LOGGER.info("VISIT no ship in this frame");
			return;
		}
		Camera camera = mc.gameRenderer.getMainCamera();
		float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
		Pose3dc pose = ship.renderPose(partial);
		Vec3 at = camera.getPosition();
		if (ship.getLevel() != mc.level) {
			Level home = mc.level.dimension() == Space.LEVEL ? ship.getLevel() : mc.level;
			CubismLink.Planet planet = CubismLink.planet(home);
			at = mc.level == home ? planet.fromCenter(at) : planet.stored(at);
		}
		if (at == null || at.distanceTo(new Vec3(pose.position().x(), pose.position().y(), pose.position().z())) > 100.0) {
			// A seated player changes level in the middle of a frame, after the camera was placed.
			return;
		}
		var box = ship.getPlot().getBoundingBox();
		Vector3d local = pose.transformPositionInverse(new Vector3d(at.x, at.y, at.z)).sub(box.minX(), box.minY() + 1.0, box.minZ());
		Vec3 eye = new Vec3(local.x, local.y, local.z);
		Quaternionf turn = new Quaternionf(pose.orientation()).conjugate().mul(camera.rotation());
		frames++;
		least = Math.min(least, eye.y);
		most = Math.max(most, eye.y);
		if (lastEye != null) {
			double step = eye.distanceTo(lastEye);
			double angle = Math.toDegrees(2.0 * Math.acos(Math.min(1.0, Math.abs(new Quaternionf(turn).mul(new Quaternionf(LAST_TURN).conjugate()).w))));
			mostStep = Math.max(mostStep, step);
			mostTurn = Math.max(mostTurn, angle);
			boolean crossed = lastLevel != mc.level;
			if (crossed) {
				crossings++;
				shots = 3;
			}
			if (crossed || step > 0.05 || angle > 1.0) {
				LOGGER.info("VISIT frame {} of {} in {}, ship in {}: eye {} moved {}, turned {}, up {}", frames, scene, mc.level.dimension().location().getPath(), ship.getLevel().dimension().location().getPath(),
					eye, step, angle, turn.transform(new Vector3f(0.0F, 1.0F, 0.0F)));
			}
		}
		if (shots-- > 0) {
			shot(mc, String.format(Locale.ROOT, "d_%s_%05d_%s", scene, frames, mc.level.dimension().location().getPath()));
		}
		lastEye = eye;
		LAST_TURN.set(turn);
		lastLevel = mc.level;
	}

	private DeckSteps() {
	}
}
