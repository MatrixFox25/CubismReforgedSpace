package dev.cubismspace.test.client;

import static dev.cubismspace.test.client.SpaceVisit.command;
import static dev.cubismspace.test.client.SpaceVisit.shot;

import dev.cubismspace.client.PlanetPicture;
import dev.cubismspace.geometry.Surface;
import dev.cubismspace.geometry.Tile;
import dev.cubismspace.geometry.TileColumns;
import dev.cubismspace.picture.ClientPictures;
import dev.cubismspace.picture.TilePayload;
import dev.cubismspace.test.client.SpaceVisit.Step;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.Deflater;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * What the picture of a planet costs a client, in the worst case: a planet that somebody saw all of, with hills everywhere. The
 * server is asked for each tile as always, but what it answers is replaced. Lines of the report hold {@code COST}.
 */
final class CostSteps {
	private static final int[] HALVES = {192, 1024};
	private static final int[] DISTANCES = {600, 5000};
	private static final int SAMPLE = 80;

	private static long frames;
	private static long began;
	private static long plainBytes;
	private static long sentBytes;
	private static int tiles;

	static List<Step> steps() {
		ClientPictures real = ClientPictures.receiver();
		NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post event) -> frames++);
		List<Step> steps = new ArrayList<>();
		steps.add(new Step(100, "to space", mc -> {
			mc.options.hideGui = true;
			mc.options.enableVsync().set(false);
			mc.options.framerateLimit().set(260);
			command(mc, "gamemode spectator");
			command(mc, "time set 6000");
			command(mc, "execute in cubismspace:space run tp @s 0 2000 0");
		}));
		steps.add(new Step(100, "a planet of its own", mc -> ClientPictures.receiver(new ClientPictures() {
			@Override
			public void surface(Surface surface) {
			}

			@Override
			public void tile(TilePayload tile) {
				TilePayload full = full(tile.tile());
				count(full);
				real.tile(full);
			}
		})));
		for (int half : HALVES) {
			for (int distance : DISTANCES) {
				double up = half + distance;
				Vec3 from = new Vec3(0.5 * up, up, 0.5 * up);
				steps.add(new Step(5, "to " + from, mc -> {
					PlanetPicture.clear();
					command(mc, String.format(Locale.ROOT, "tp @s %.1f %.1f %.1f", from.x, from.y, from.z));
				}));
				steps.add(new Step(20, "look", mc -> {
					Vec3 way = from.reverse().normalize();
					mc.player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
					mc.player.setXRot((float) Math.toDegrees(-Math.asin(way.y)));
				}));
				steps.add(new Step(20, "start", mc -> start()));
				steps.add(new Step(SAMPLE, "without", mc -> {
					report(half, distance, "without the planet");
					plainBytes = sentBytes = tiles = 0;
					real.surface(Surface.plain(half));
				}));
				steps.add(new Step(160, "start", mc -> start()));
				steps.add(new Step(SAMPLE, "with", mc -> {
					report(half, distance, "with it: " + PlanetPicture.describe() + ", got " + tiles + " tiles, " + plainBytes / 1000 + " kB, packed " + sentBytes / 1000 + " kB");
					shot(mc, "k_" + half + "_" + distance);
				}));
			}
		}
		steps.add(new Step(5, "home again", mc -> {
			mc.options.enableVsync().set(true);
			mc.options.framerateLimit().set(120);
			command(mc, "execute in minecraft:overworld run tp @s 0 300 0");
			command(mc, "gamemode creative");
		}));
		steps.add(new Step(40, "end", Minecraft::stop));
		return steps;
	}

	private static void start() {
		frames = 0;
		began = System.nanoTime();
	}

	private static void report(int half, int distance, String what) {
		SpaceVisit.LOGGER.info("COST half {} from {} blocks: {} ms for a frame {}", half, distance, String.format(Locale.ROOT, "%.2f", (System.nanoTime() - began) / 1e6 / frames), what);
	}

	private static TilePayload full(Tile tile) {
		TileColumns columns = new TileColumns();
		for (int i = 0; i < Tile.COLUMNS; i++) {
			for (int j = 0; j < Tile.COLUMNS; j++) {
				double u = tile.u() + (i + 0.5) * tile.column();
				double v = tile.v() + (j + 0.5) * tile.column();
				// Hills, and trees on them.
				double hills = 20.0 + 15.0 * Math.sin(u / 41.0 + tile.face().ordinal()) * Math.cos(v / 29.0);
				long hash = (long) Math.floor(u) * 341873128712L + (long) Math.floor(v) * 132897987541L;
				hash = (hash ^ hash >>> 21) * 0x9E3779B97F4A7C15L;
				int tree = (hash >>> 60) < 4 ? 5 : 0;
				columns.set(i, j, (short) (hills + tree), tree > 0 ? 0x3F6B2A : 0x7FB238);
			}
		}
		return new TilePayload(tile, columns.stamp(), columns);
	}

	private static void count(TilePayload tile) {
		FriendlyByteBuf out = new FriendlyByteBuf(Unpooled.buffer());
		TilePayload.CODEC.encode(out, tile);
		byte[] plain = new byte[out.readableBytes()];
		out.readBytes(plain);
		out.release();
		// Packed like the connection does it.
		Deflater deflater = new Deflater();
		deflater.setInput(plain);
		deflater.finish();
		sentBytes += deflater.deflate(new byte[plain.length + 100]);
		deflater.end();
		plainBytes += plain.length;
		tiles++;
	}

	private CostSteps() {
	}
}
