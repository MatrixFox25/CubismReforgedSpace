package dev.cubismspace.test.client;

import static dev.cubismspace.test.client.SpaceVisit.check;
import static dev.cubismspace.test.client.SpaceVisit.command;
import static dev.cubismspace.test.client.SpaceVisit.shot;

import dev.cubismspace.Space;
import dev.cubismspace.geometry.CubeFace;
import dev.cubismspace.link.CubismLink;
import dev.cubismspace.portal.PortalSettings;
import dev.cubismspace.portal.SpacePortal;
import dev.cubismspace.test.client.SpaceVisit.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import qouteall.imm_ptl.core.ClientWorldLoader;
import qouteall.imm_ptl.core.portal.global_portals.GlobalPortalStorage;

/** What a portal looks like and costs when nobody goes through it, and the ground at the edges. For a cube of 24 chunks. */
final class PortalLooks {
	/** 20 blocks before a portal, which stands at 915. */
	private static final double BEFORE = 895.0;
	private static final double BEHIND = 935.0;
	private static final int DRAWN = 200;
	/** Less than the 20 blocks, so no portal is drawn. */
	private static final int NOT_DRAWN = 16;
	private static final int HALF = 192;

	private record Spot(String name, boolean home, Vec3 at, int portals) {
	}

	private static final List<Spot> SPOTS = List.of(
		new Spot("one", true, new Vec3(30.0, BEFORE, 40.0), 1),
		new Spot("two", true, new Vec3(BEFORE, BEFORE, 40.0), 2),
		new Spot("three", true, new Vec3(BEFORE, BEFORE, BEFORE), 3),
		new Spot("space_one", false, new Vec3(BEHIND, 30.0, 40.0), 1),
		new Spot("space_two", false, new Vec3(BEHIND, 40.0, BEHIND), 2)
	);

	private static long frames;
	private static long began;

	/** Takes each picture with and without the portals. Nothing stands behind them, so the two have to be the same. */
	static List<Step> lines() {
		List<Step> steps = begin();
		float[][] looks = {{0.0F, -60.0F}, {45.0F, 0.0F}, {135.0F, -30.0F}, {-90.0F, 35.0F}, {-135.0F, 80.0F}};
		for (int time : new int[] {6000, 18000}) {
			for (Spot spot : SPOTS) {
				go(steps, spot, time);
				for (int i = 0; i < looks.length; i++) {
					float[] look = looks[i];
					String name = "l_" + (time == 6000 ? "day_" : "night_") + spot.name + "_" + i;
					steps.add(new Step(2, "look", mc -> {
						mc.player.setYRot(look[0]);
						mc.player.setXRot(look[1]);
						drawDistance(DRAWN);
					}));
					steps.add(new Step(6, "with portals", mc -> {
						shot(mc, name + "_a");
						drawDistance(NOT_DRAWN);
					}));
					steps.add(new Step(6, "without", mc -> shot(mc, name + "_b")));
				}
			}
		}
		return end(steps);
	}

	static List<Step> cost() {
		NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post event) -> frames++);
		List<Step> steps = begin();
		steps.add(new Step(1, "as fast as it goes", mc -> {
			mc.options.enableVsync().set(false);
			mc.options.framerateLimit().set(260);
		}));
		for (Spot spot : SPOTS) {
			go(steps, spot, 6000);
			// Twice each and in turn, as the first frames at a place cost more.
			for (int round = 0; round < 2; round++) {
				for (int distance : new int[] {NOT_DRAWN, DRAWN}) {
					steps.add(new Step(5, "set", mc -> {
						mc.player.setYRot(45.0F);
						mc.player.setXRot(spot.home ? -35.0F : 35.0F);
						drawDistance(distance);
					}));
					steps.add(new Step(10, "start", mc -> {
						frames = 0;
						began = System.nanoTime();
					}));
					steps.add(new Step(40, "measured", mc -> SpaceVisit.LOGGER.info("VISIT RESULT {}: {} ms for a frame with {} portals",
						spot.name, String.format(Locale.ROOT, "%.2f", (System.nanoTime() - began) / 1e6 / frames), distance == DRAWN ? spot.portals : 0)));
				}
			}
		}
		return end(steps);
	}

	private static List<Step> begin() {
		List<Step> steps = new ArrayList<>();
		steps.add(new Step(100, "ready", mc -> {
			mc.options.hideGui = true;
			command(mc, "gamemode spectator");
			command(mc, "weather clear");
			command(mc, "gamerule doDaylightCycle false");
			command(mc, "execute in cubismspace:space run kill @e[type=minecraft:pig]");
		}));
		return steps;
	}

	private static void go(List<Step> steps, Spot spot, int time) {
		steps.add(new Step(5, "to " + spot.name, mc -> {
			command(mc, "time set " + time);
			command(mc, String.format(Locale.ROOT, "execute in %s run tp @s %.1f %.1f %.1f", spot.home ? "minecraft:overworld" : "cubismspace:space", spot.at.x, spot.at.y, spot.at.z));
		}));
		steps.add(new Step(40, "wait", mc -> mc.player.setDeltaMovement(Vec3.ZERO)));
	}

	private static List<Step> end(List<Step> steps) {
		steps.add(new Step(5, "as before", mc -> {
			drawDistance(DRAWN);
			mc.options.enableVsync().set(true);
			mc.options.framerateLimit().set(120);
			command(mc, "gamerule doDaylightCycle true");
			command(mc, "gamemode creative");
		}));
		steps.add(new Step(20, "end", Minecraft::stop));
		return steps;
	}

	private static void drawDistance(int blocks) {
		((ModConfigSpec.IntValue) PortalSettings.CLIENT.getValues().get("portalDrawDistance")).set(blocks);
	}

	/** A place over the ground near an edge, from the center of the planet. */
	private record Side(CubeFace face, double x, double y, double z) {
		/** @param second true for the face of the second axis. The two parts are then the other way round */
		static Side of(int[] axis, double height, double toEdge, boolean second) {
			double[] at = new double[3];
			at[axis[second ? 1 : 0]] = height;
			at[axis[second ? 0 : 1]] = toEdge;
			at[axis[2]] = 20.0;
			for (CubeFace face : CubeFace.values()) {
				if (face.x(0.0, 1.0, 0.0) * at[0] + face.y(0.0, 1.0, 0.0) * at[1] + face.z(0.0, 1.0, 0.0) * at[2] == Math.abs(height)) {
					return new Side(face, at[0], at[1], at[2]);
				}
			}
			throw new IllegalStateException();
		}

		/** The chunk below it. */
		ChunkPos chunk(Minecraft mc) {
			double u = this.face.x(1.0, 0.0, 0.0) * this.x + this.face.y(1.0, 0.0, 0.0) * this.y + this.face.z(1.0, 0.0, 0.0) * this.z;
			double v = this.face.x(0.0, 0.0, 1.0) * this.x + this.face.y(0.0, 0.0, 1.0) * this.y + this.face.z(0.0, 0.0, 1.0) * this.z;
			return CubismLink.planet(mc.level).chunkAt(this.face, (int) u, (int) v);
		}

		/** True when the client has the ground there and in the chunks around it. */
		boolean shows(Minecraft mc) {
			return ground(mc, this.chunk(mc));
		}
	}

	/**
	 * Flies over all 12 edges and looks for the ground on both sides of each, then dies and comes back. {@code -Pface=again} only
	 * looks where it joined, which is the last edge.
	 */
	static List<Step> ground() {
		List<Step> steps = new ArrayList<>();
		int[][] axes = {{0, 1, 2}, {1, 2, 0}, {2, 0, 1}};
		Side last = Side.of(axes[2], -(HALF + 70.0), -(HALF - 20.0), false);
		Side acrossLast = Side.of(axes[2], -(HALF + 70.0), -(HALF - 20.0), true);
		if ("again".equals(System.getProperty("cubismspace.visit.face"))) {
			steps.add(new Step(400, mc -> last.shows(mc) && acrossLast.shows(mc), "ground after joining again", mc -> shot(mc, "g_again")));
			steps.add(new Step(20, "end", Minecraft::stop));
			return steps;
		}
		steps.add(new Step(40, "ready", mc -> {
			command(mc, "gamemode creative");
			command(mc, "time set 6000");
			command(mc, "gamerule doImmediateRespawn true");
			mc.player.getAbilities().setFlyingSpeed(0.0F);
		}));
		for (int[] axis : axes) {
			for (int signs = 0; signs < 4; signs++) {
				edge(steps, axis, (signs & 1) == 0 ? 1 : -1, (signs & 2) == 0 ? 1 : -1);
			}
		}
		steps.add(new Step(5, "die", mc -> command(mc, "kill @s")));
		steps.add(new Step(5, mc -> !mc.player.isAlive(), "dead", mc -> {
		}));
		steps.add(new Step(400, mc -> mc.player.isAlive() && ground(mc, mc.player.chunkPosition()), "ground after death", mc -> go(mc, last)));
		steps.add(new Step(400, mc -> there(mc, last) && last.shows(mc) && acrossLast.shows(mc), "ground at the last edge after death", mc -> shot(mc, "g_last")));
		steps.add(new Step(20, "end", Minecraft::stop));
		return steps;
	}

	private static void edge(List<Step> steps, int[] axis, int one, int two) {
		Side from = Side.of(axis, one * (HALF + 70.0), two * (HALF - 50.0), false);
		// On the other side the two axes change their parts.
		Side here = Side.of(axis, one * (HALF + 70.0), two * (HALF - 20.0), false);
		Side there = Side.of(axis, two * (HALF + 70.0), one * (HALF - 20.0), true);
		String name = " the edge of " + here.face + " and " + there.face;
		steps.add(new Step(2, "to" + name, mc -> go(mc, from)));
		steps.add(new Step(600, mc -> there(mc, from) && here.shows(mc) && there.shows(mc), "ground on both sides before" + name, mc -> {
		}));
		steps.add(new Step(200, mc -> {
			ChunkPos to = here.chunk(mc);
			ChunkPos start = from.chunk(mc);
			boolean crossed = mc.player.chunkPosition().getChessboardDistance(there.chunk(mc)) < 12;
			// The way is the one of the first face, so it ends with the crossing.
			mc.player.setDeltaMovement(crossed ? Vec3.ZERO : new Vec3(Integer.signum(to.x - start.x), 0.0, Integer.signum(to.z - start.z)).scale(0.8));
			return crossed;
		}, "crossed" + name, mc -> check(here.shows(mc) && there.shows(mc), "ground on both sides right after" + name)));
		steps.add(new Step(20, "waited", mc -> check(here.shows(mc) && there.shows(mc), "ground on both sides a second after" + name)));
	}

	private static void go(Minecraft mc, Side to) {
		command(mc, String.format(Locale.ROOT, "tp @s %.1f %.1f %.1f", to.x, to.y, to.z));
		mc.player.setDeltaMovement(Vec3.ZERO);
	}

	private static boolean there(Minecraft mc, Side at) {
		return mc.player.chunkPosition().equals(at.chunk(mc));
	}

	private static boolean ground(Minecraft mc, ChunkPos middle) {
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				LevelChunk chunk = mc.level.getChunkSource().getChunk(middle.x + x, middle.z + z, ChunkStatus.FULL, false);
				if (chunk == null || chunk instanceof EmptyLevelChunk || chunk.getHighestFilledSectionIndex() < 0) {
					return false;
				}
			}
		}
		return true;
	}

	/** The setting takes the portals away and puts them up again while the game runs. The world was played with portals before. */
	static List<Step> setting() {
		List<Step> steps = new ArrayList<>();
		steps.add(new Step(100, "ready", mc -> {
			portals(mc, 6);
			spaceTravel(false);
		}));
		steps.add(new Step(40, "off", mc -> {
			portals(mc, 0);
			command(mc, "gamemode creative");
			command(mc, String.format(Locale.ROOT, "tp @s 30 %.1f 40", BEFORE + 18.0));
		}));
		steps.add(new Step(30, "up", mc -> mc.player.setDeltaMovement(0.0, 3.0, 0.0)));
		steps.add(new Step(60, "no way out", mc -> {
			Vec3 at = CubismLink.planet(mc.level).fromCenter(mc.player.position());
			check(at != null && at.y > 917.0, "still at home past the place of the portal, at " + at);
			spaceTravel(true);
		}));
		steps.add(new Step(40, "on again", mc -> portals(mc, 6)));
		steps.add(new Step(20, "end", Minecraft::stop));
		return steps;
	}

	private static void spaceTravel(boolean on) {
		((ModConfigSpec.BooleanValue) PortalSettings.SERVER.getValues().get("spaceTravel")).set(on);
		PortalSettings.SERVER.save();
	}

	private static void portals(Minecraft mc, int expected) {
		for (ServerLevel level : List.of(mc.getSingleplayerServer().overworld(), mc.getSingleplayerServer().getLevel(Space.LEVEL))) {
			long there = GlobalPortalStorage.getGlobalPortals(level).stream().filter(SpacePortal.class::isInstance).count();
			check(there == expected, there + " portals in " + level.dimension().location() + " on the server");
		}
		long seen = GlobalPortalStorage.getGlobalPortals(mc.level).stream().filter(SpacePortal.class::isInstance).count();
		check(seen == expected, seen + " portals on the client");
	}

	/** Two players on a server, one on each side of a portal: {@code Dev}, an operator, and {@code -Pname=Dev2}. */
	static List<Step> other() {
		List<Step> steps = new ArrayList<>();
		boolean first = "Dev".equals(Minecraft.getInstance().getUser().getName());
		steps.add(new Step(1200, mc -> mc.getConnection().getOnlinePlayers().size() == 2, "two players", mc -> {
			if (first) {
				command(mc, "time set 6000");
				command(mc, "gamemode creative @a");
				command(mc, "execute in cubismspace:space run tp Dev2 923 17 23 90 0");
				command(mc, "execute in minecraft:overworld run tp Dev 907 17 23 -90 0");
			}
		}));
		steps.add(new Step(200, "look", mc -> {
			mc.options.hideGui = true;
			mc.player.setDeltaMovement(Vec3.ZERO);
			mc.player.setYRot(first ? -90.0F : 90.0F);
			mc.player.setXRot(0.0F);
		}));
		steps.add(new Step(60, "seen", mc -> {
			ClientLevel behind = ClientWorldLoader.getOptionalWorld(first ? Space.LEVEL : Level.OVERWORLD);
			check(behind != null && behind.players().stream().anyMatch(player -> player != mc.player), "the other player is behind the portal");
			shot(mc, "o_" + (first ? "from_home" : "from_space"));
		}));
		// One after the other: the first goes through, and the second watches.
		steps.add(new Step(40, "through", mc -> {
		}));
		for (int i = 0; i < 20; i++) {
			int at = i;
			steps.add(new Step(2, "watch", mc -> {
				if (first) {
					mc.player.setDeltaMovement(0.3, 0.0, 0.0);
				}
				shot(mc, String.format(Locale.ROOT, "o_%s_%02d", first ? "goes" : "watches", at));
			}));
		}
		steps.add(new Step(20, "through", mc -> {
			check(mc.level.dimension() == Space.LEVEL, "in space at " + mc.player.position());
			check(mc.level.players().size() == 2, "both players on this side");
			shot(mc, "o_" + (first ? "first" : "second") + "_after");
		}));
		steps.add(new Step(200, "end", Minecraft::stop));
		return steps;
	}

	private PortalLooks() {
	}
}
