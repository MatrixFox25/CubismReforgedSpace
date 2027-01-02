package dev.cubismspace.test;

import dev.cubismspace.Space;
import dev.cubismspace.link.CubismLink;
import dev.cubismspace.ship.Crewed;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Those on the deck of a ship in space are pulled to it. Registered only when Sable is there. */
@PrefixGameTestTemplate(false)
public final class CrewTests {
	private static final String EMPTY = "empty";
	private static final int HALF = 4;

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 600, batch = "crew_level")
	public static void onALevelShip(GameTestHelper helper) {
		stays(helper, new Vec3(3000.0, 100.0, 0.0), new Quaterniond(), new Vector3d());
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 600, batch = "crew_side")
	public static void onAShipOnItsSide(GameTestHelper helper) {
		stays(helper, new Vec3(3200.0, 100.0, 0.0), new Quaterniond().rotateZ(-Math.PI / 2.0), new Vector3d());
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 600, batch = "crew_over")
	public static void onAShipUpsideDown(GameTestHelper helper) {
		stays(helper, new Vec3(3400.0, 100.0, 0.0), new Quaterniond().rotateX(3.0).rotateY(0.7), new Vector3d());
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 600, batch = "crew_turning")
	public static void onATurningShip(GameTestHelper helper) {
		stays(helper, new Vec3(3600.0, 100.0, 0.0), new Quaterniond().rotateX(0.5), new Vector3d(0.3, 0.2, 0.4));
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 1200, batch = "crew_up")
	public static void upAndBack(GameTestHelper helper) {
		crosses(helper, new Vec3(0.02, 1.0, -0.03), new Vec3(0.0, 4.0, 0.0), new Quaterniond());
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 1200, batch = "crew_east")
	public static void eastAndBack(GameTestHelper helper) {
		crosses(helper, new Vec3(1.0, 0.05, 0.02), new Vec3(4.0, 0.0, 0.0), new Quaterniond().rotateZ(-Math.PI / 2.0));
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 1200, batch = "crew_down")
	public static void downAndBack(GameTestHelper helper) {
		crosses(helper, new Vec3(-0.03, -1.0, 0.02), new Vec3(0.0, -4.0, 0.0), new Quaterniond().rotateX(Math.PI));
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 1200, batch = "crew_edge")
	public static void overAnEdgeAndBack(GameTestHelper helper) {
		crosses(helper, new Vec3(1.0, 1.0, 0.02), new Vec3(3.0, 3.0, 0.0), new Quaterniond().rotateZ(-Math.PI / 4.0));
	}

	/** One on board, and where it was put on the deck. */
	private static final class Mate {
		private final UUID id;
		private final String name;
		/** Null until it has landed on a ship that turns. */
		private Vec3 place;

		private Mate(Entity entity, String name, Vec3 place) {
			this.id = entity.getUUID();
			this.name = name;
			this.place = place;
		}

		private Entity entity(ServerLevel... levels) {
			for (ServerLevel level : levels) {
				Entity entity = level.getEntity(this.id);
				if (entity != null) {
					return entity;
				}
			}
			throw new IllegalStateException(this.name + " is gone");
		}
	}

	/** Puts a pig and an item over the deck, in the axes of the ship. */
	private static List<Mate> board(ServerLevel level, ServerSubLevel ship) {
		List<Mate> mates = new ArrayList<>();
		Pig pig = EntityType.PIG.create(level);
		pig.goalSelector.removeAllGoals(goal -> true);
		put(level, ship, pig, new Vec3(1.5, 1.0, 1.0));
		mates.add(new Mate(pig, "the pig", new Vec3(1.5, 0.0, 1.0)));
		ItemEntity item = new ItemEntity(level, 0.0, 0.0, 0.0, new ItemStack(Items.DIAMOND));
		put(level, ship, item, new Vec3(-1.5, 1.0, 1.0));
		mates.add(new Mate(item, "the item", new Vec3(-1.5, 0.0, 1.0)));
		return mates;
	}

	static void put(ServerLevel level, SubLevel ship, Entity entity, Vec3 overDeck) {
		Vector3d middle = ship.logicalPose().transformPosition(onShip(ship, overDeck.add(0.0, entity.getBbHeight() / 2.0, 0.0)));
		entity.setPos(middle.x, middle.y - entity.getBbHeight() / 2.0, middle.z);
		entity.setDeltaMovement(Vec3.ZERO);
		level.addFreshEntity(entity);
	}

	/** A place in the blocks of a ship, from the middle of the top of its lowest layer. */
	private static Vector3d onShip(SubLevel ship, Vec3 overDeck) {
		var box = ship.getPlot().getBoundingBox();
		return new Vector3d((box.minX() + box.maxX() + 1) / 2.0 + overDeck.x, box.minY() + 1.0 + overDeck.y, (box.minZ() + box.maxZ() + 1) / 2.0 + overDeck.z);
	}

	/** Where the feet are, from the middle of the top of the deck. */
	public static Vec3 feet(SubLevel ship, Entity entity) {
		Pose3dc pose = ship.logicalPose();
		Vector3d feet = pose.transformPositionInverse(dev.ryanhcode.sable.Sable.HELPER.getFeetPos(entity, 0.0F), new Vector3d()).sub(onShip(ship, Vec3.ZERO));
		return new Vec3(feet.x, feet.y, feet.z);
	}

	private static void stays(GameTestHelper helper, Vec3 at, Quaterniond turn, Vector3d spin) {
		ServerLevel space = helper.getLevel().getServer().getLevel(Space.LEVEL);
		clear(space);
		ShipTests.area(space, at, true);
		WeightlessnessTests.whenTicking(helper, space, at, () -> {
			ServerSubLevel ship = ShipTests.plate(space, at, HALF);
			var pipeline = SubLevelPhysicsSystem.require(space).getPipeline();
			pipeline.teleport(ship, new Vector3d(at.x, at.y, at.z), turn);
			pipeline.addLinearAndAngularVelocity(ship, new Vector3d(), spin);
			helper.runAfterDelay(2, () -> {
				List<Mate> mates = board(space, ship);
				if (spin.length() > 0.0) {
					mates.forEach(mate -> mate.place = null);
				}
				helper.runAfterDelay(40, () -> {
					for (Mate mate : mates) {
						onDeck(helper, ship, mate, space);
					}
					((Pig) mates.getFirst().entity(space)).jumpFromGround();
					helper.runAfterDelay(6, () -> {
						Entity pig = mates.getFirst().entity(space);
						double height = feet(ship, pig).y;
						helper.assertTrue(height > 0.8 && height < 1.6, "the pig jumped " + height + " blocks");
					});
					helper.runAfterDelay(60, () -> {
						for (Mate mate : mates) {
							onDeck(helper, ship, mate, space);
							double slid = feet(ship, mate.entity(space)).distanceTo(mate.place);
							// The pig jumped in between, and a ship that turns goes on turning under it.
							helper.assertTrue(slid < (mate == mates.getFirst() ? 0.3 : 0.02), mate.name + " slid by " + slid);
						}
						if (spin.length() == 0.0) {
							helper.assertTrue(ShipTests.at(ship).distanceTo(at) < 0.01, "the crew moved the ship to " + ShipTests.at(ship));
						}
						Entity pig = mates.getFirst().entity(space);
						// Off the rail, with a good push.
						Vector3d push = ship.logicalPose().orientation().transform(new Vector3d(1.5, 0.5, 0.0));
						pig.setDeltaMovement(push.x, push.y, push.z);
						helper.runAfterDelay(60, () -> {
							Vec3 feet = feet(ship, pig);
							helper.assertTrue(feet.x > HALF + 3.0, "the pig did not leave the ship, and is at " + feet);
							helper.assertTrue(((Crewed) pig).cubismspace$footing() == null, "the ship still pulls the pig");
							Vec3 before = pig.position();
							helper.runAfterDelay(20, () -> {
								helper.assertTrue(pig.position().distanceTo(before) < 3.0, "the pig floats on by " + pig.position().subtract(before));
								mates.forEach(mate -> mate.entity(space).discard());
								ShipTests.remove(space, ship);
								ShipTests.area(space, at, false);
								helper.succeed();
							});
						});
					});
				});
			});
		});
	}

	/** Takes away what a test that failed has left. */
	public static void clear(ServerLevel level) {
		ShipTests.ships(level).forEach(ship -> ShipTests.remove(level, ship));
	}

	private static void unhurt(GameTestHelper helper, Entity entity) {
		if (entity instanceof LivingEntity living) {
			helper.assertTrue(living.getHealth() == living.getMaxHealth(), "the pig was hurt by " + living.getLastDamageSource());
		}
	}

	private static void onDeck(GameTestHelper helper, SubLevel ship, Mate mate, ServerLevel... levels) {
		Entity entity = mate.entity(levels);
		Vec3 feet = feet(ship, entity);
		if (mate.place == null) {
			mate.place = new Vec3(feet.x, 0.0, feet.z);
		}
		helper.assertTrue(feet.distanceTo(mate.place) < 0.5, mate.name + " is at " + feet + " and not at " + mate.place + " on the deck");
		unhurt(helper, entity);
		helper.assertTrue(entity.onGround(), mate.name + " does not stand");
	}

	/** The crew goes out through a portal on a ship whose deck points to where it flies, and back in. */
	private static void crosses(GameTestHelper helper, Vec3 side, Vec3 velocity, Quaterniond turn) {
		ServerLevel home = helper.getLevel().getServer().overworld();
		ServerLevel space = home.getServer().getLevel(Space.LEVEL);
		CubismLink.Planet planet = CubismLink.planet(home);
		Vec3 portal = side.scale(planet.portals().half());
		Vec3 start = portal.subtract(velocity.scale(1.5));
		clear(home);
		clear(space);
		Stream.of(home, space).flatMap(each -> each.getEntities(EntityType.SHEEP, sheep -> true).stream()).toList().forEach(Entity::discard);
		ShipTests.area(home, planet.stored(portal), true);
		ShipTests.area(space, portal, true);
		WeightlessnessTests.whenTicking(helper, home, planet.stored(portal), () -> WeightlessnessTests.whenTicking(helper, space, portal, () -> {
			ServerSubLevel ship = ShipTests.plate(home, planet.stored(start), HALF);
			SubLevelPhysicsSystem.require(home).getPipeline().teleport(ship, new Vector3d(planet.stored(start).x, planet.stored(start).y, planet.stored(start).z), turn);
			helper.runAfterDelay(2, () -> {
				List<Mate> mates = board(home, ship);
				CargoTests.load(home, ship);
				helper.runAfterDelay(30, () -> {
					mates.forEach(mate -> onDeck(helper, ship, mate, home));
					ShipTests.push(home, ship, velocity);
					watch(helper, home, space, planet, portal, velocity, mates, false, 0);
				});
			});
		}));
	}

	private static void watch(GameTestHelper helper, ServerLevel home, ServerLevel space, CubismLink.Planet planet, Vec3 portal, Vec3 out, List<Mate> mates, boolean back, int ticks) {
		boolean inSpace = !ShipTests.ships(space).isEmpty();
		ServerLevel level = inSpace ? space : home;
		ServerSubLevel ship = ShipTests.ships(level).getFirst();
		Vec3 at = inSpace ? ShipTests.at(ship) : planet.fromCenter(ShipTests.at(ship));
		double far = at.subtract(portal).dot(out.normalize());
		CargoTests.check(helper, level, ship);
		List<? extends Sheep> riders = Stream.of(home, space).flatMap(each -> each.getEntities(EntityType.SHEEP, sheep -> sheep.isAlive()).stream()).toList();
		helper.assertTrue(riders.size() == 1, "the riders: " + riders);
		if (!back && far > 6.0 || back && far < -6.0) {
			// Immersive Portals takes a mob off its seat when the ship changes level, and puts it back half a second later.
			helper.assertTrue(riders.getFirst().isPassenger() && riders.getFirst().level() == level, "the rider is not on the seat: " + riders);
		}
		for (Mate mate : mates) {
			unhurt(helper, mate.entity(home, space));
			if (mate.entity(home, space) instanceof Pig pig) {
				// Behind a portal it is a new pig, which would go for a walk.
				pig.goalSelector.removeAllGoals(goal -> true);
			}
		}
		if (!back && far > 6.0 || back && far < -6.0) {
			mates.forEach(mate -> {
				Entity entity = mate.entity(home, space);
				helper.assertTrue(entity.level() == level, mate.name + " is in " + entity.level().dimension().location() + " and the ship is not");
				onDeck(helper, ship, mate, home, space);
			});
			if (back) {
				mates.forEach(mate -> mate.entity(home, space).discard());
				riders.forEach(Entity::discard);
				ShipTests.remove(level, ship);
				ShipTests.area(home, planet.stored(portal), false);
				ShipTests.area(space, portal, false);
				helper.succeed();
				return;
			}
			ShipTests.push(level, ship, out.reverse());
		}
		boolean now = back || far > 6.0;
		helper.runAfterDelay(1, () -> watch(helper, home, space, planet, portal, out, mates, now, ticks + 1));
	}

	private CrewTests() {
	}
}
