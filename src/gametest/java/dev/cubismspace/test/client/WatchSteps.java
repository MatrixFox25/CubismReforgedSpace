package dev.cubismspace.test.client;

import static dev.cubismspace.test.client.SpaceVisit.check;
import static dev.cubismspace.test.client.SpaceVisit.command;
import static dev.cubismspace.test.client.SpaceVisit.shot;

import dev.cubismspace.Space;
import dev.cubismspace.link.CubismLink;
import dev.cubismspace.test.CargoTests;
import dev.cubismspace.test.CrewTests;
import dev.cubismspace.test.ShipTests;
import dev.cubismspace.test.client.SpaceVisit.Step;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import qouteall.imm_ptl.core.ClientWorldLoader;

/** Someone outside, in near space ({@code -Pface=home}) or in space, watches a ship with cargo go through a portal and come back. */
final class WatchSteps {
	private static final Logger LOGGER = LoggerFactory.getLogger("cubismspace-visit");
	private static final double SPEED = 4.0;
	private static final double PORTAL = 915.0;

	private static boolean measuring;
	private static double way;
	private static final Map<ResourceKey<Level>, Double> LAST = new HashMap<>();
	private static long lastTime;
	private static double lastPlace = Double.NaN;
	private static double worst;
	private static int frames;
	private static int none;

	static List<Step> steps() {
		NeoForge.EVENT_BUS.addListener(WatchSteps::onFrame);
		boolean home = !"space".equals(System.getProperty("cubismspace.visit.face"));
		Vec3 eye = home ? new Vec3(22.0, PORTAL - 14.0, 0.0) : new Vec3(22.0, PORTAL + 14.0, 0.0);
		List<Step> steps = new ArrayList<>();
		steps.add(new Step(100, "ready", mc -> {
			mc.options.hideGui = true;
			mc.options.bobView().set(false);
			command(mc, "gamemode creative");
			command(mc, "time set 6000");
			mc.player.getAbilities().flying = true;
			command(mc, String.format(Locale.ROOT, "execute in %s run tp @s %.1f %.1f %.1f 90 %d", home ? "minecraft:overworld" : "cubismspace:space", eye.x, eye.y, eye.z, home ? -30 : 30));
		}));
		steps.add(new Step(100, "the ship", mc -> DeckSteps.server(mc, server -> {
			ServerLevel level = server.overworld();
			server.getAllLevels().forEach(CrewTests::clear);
			ServerSubLevel ship = ShipTests.plate(level, CubismLink.planet(level).stored(new Vec3(0.0, PORTAL - 10.0, 0.0)), 4);
			CargoTests.load(level, ship);
			ShipTests.push(level, ship, Vec3.ZERO);
		})));
		steps.add(new Step(40, "out", mc -> go(mc, SPEED)));
		steps.add(new Step(110, "back", mc -> {
			result("out");
			go(mc, -SPEED);
		}));
		steps.add(new Step(110, "done", mc -> result("back")));
		steps.add(new Step(10, "end", Minecraft::stop));
		return steps;
	}

	private static void go(Minecraft mc, double speed) {
		DeckSteps.fly(mc, new Vec3(0.0, speed, 0.0));
		way = speed;
		measuring = true;
		lastPlace = Double.NaN;
		worst = 0.0;
		frames = 0;
		none = 0;
	}

	private static void result(String part) {
		measuring = false;
		LOGGER.info("VISIT RESULT {}: {} frames, {} without a ship, at most {} blocks back or too far from one to the next", part, frames, none, worst);
		check(none == 0 && worst < 0.2, "no jump on the way " + part);
	}

	private static void onFrame(RenderFrameEvent.Post event) {
		Minecraft mc = Minecraft.getInstance();
		if (!measuring || mc.level == null) {
			return;
		}
		float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
		long time = System.nanoTime();
		frames++;
		StringBuilder seen = new StringBuilder();
		double place = Double.NaN;
		for (ResourceKey<Level> key : List.of(Level.OVERWORLD, Space.LEVEL)) {
			Level level = ClientWorldLoader.getOptionalWorld(key);
			SubLevelContainer container = level == null ? null : SubLevelContainer.getContainer(level);
			if (container == null) {
				continue;
			}
			for (SubLevel ship : container.getAllSubLevels()) {
				if (ship.isRemoved()) {
					continue;
				}
				var at = ((ClientSubLevel) ship).renderPose(partial).position();
				Vec3 from = new Vec3(at.x(), at.y(), at.z());
				from = key == Space.LEVEL ? from : CubismLink.planet(level).fromCenter(from);
				if (from == null) {
					continue;
				}
				seen.append(key.location().getPath()).append(' ').append(from.y).append("; ");
				if (Double.isNaN(place) || !Double.isNaN(lastPlace) && Math.abs(from.y - lastPlace) < Math.abs(place - lastPlace)) {
					place = from.y;
				}
			}
		}
		if (Double.isNaN(place)) {
			none++;
		} else if (!Double.isNaN(lastPlace)) {
			// Back, or farther than it flies in that time. After a long frame it can be less far: the client waits for the server.
			double step = (place - lastPlace) * Math.signum(way);
			double off = Math.max(-step, step - Math.abs(way) * (time - lastTime) / 1.0E9);
			if (frames > 15) {
				worst = Math.max(worst, off);
				if (off > 0.1) {
					LOGGER.info("VISIT frame {} after {} ms: {} blocks off; {}", frames, (time - lastTime) / 1_000_000, off, seen);
				}
			}
		}
		if (Math.abs(place - PORTAL) < 3.0) {
			LOGGER.info("VISIT seen {}: {}", frames, seen);
			if (frames % 4 == 0) {
				shot(mc, String.format(Locale.ROOT, "w_%s_%05d", way > 0.0 ? "out" : "back", frames));
			}
		}
		lastPlace = place;
		lastTime = time;
	}

	private WatchSteps() {
	}
}
