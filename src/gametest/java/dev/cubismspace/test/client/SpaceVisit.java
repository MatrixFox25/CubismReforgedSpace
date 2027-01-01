package dev.cubismspace.test.client;

import dev.cubismspace.Space;
import dev.cubismspace.test.CubismSpaceTest;
import java.util.List;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A scripted visit to space by {@code ./gradlew runSpaceVisit}, in the world of {@code -Pworld=<save>} or on the server of
 * {@code -Pjoin=<address>}. The player has to be allowed to use commands. It writes screenshots to read, and lines that start
 * with {@code VISIT} to the log.
 */
@EventBusSubscriber(modid = CubismSpaceTest.MOD_ID, value = Dist.CLIENT)
public final class SpaceVisit {
	private static final boolean ENABLED = Boolean.getBoolean("cubismspace.visit");
	private static final Logger LOGGER = LoggerFactory.getLogger("cubismspace-visit");
	private static final int TIMEOUT = 1200;

	private record Step(int ticks, String name, Action action) {
	}

	@FunctionalInterface
	private interface Action {
		void run(Minecraft minecraft);
	}

	/** Each step runs when its number of ticks has passed since the one before. */
	private static final List<Step> STEPS = List.of(
		new Step(100, "home", mc -> {
			mc.options.cloudStatus().set(CloudStatus.FANCY);
			mc.options.hideGui = true;
			command(mc, "gamemode creative");
			command(mc, "time set 18000");
			command(mc, "weather thunder");
		}),
		new Step(60, "a storm at night at home", mc -> shot(mc, "1_home")),
		new Step(5, "go", mc -> command(mc, "execute in cubismspace:space run tp @s 0.5 100 0.5 0 10")),
		new Step(60, "in space", mc -> {
			in(mc, Space.LEVEL);
			shot(mc, "2_empty");
			command(mc, "fill -6 97 4 6 97 16 minecraft:iron_block");
			command(mc, "fill -3 98 10 3 100 12 minecraft:glass");
			command(mc, "setblock -5 98 6 minecraft:red_wool");
			command(mc, "setblock 5 98 6 minecraft:oak_log");
		}),
		new Step(60, "a platform", mc -> {
			shot(mc, "3_platform_storm");
			command(mc, "weather clear");
		}),
		// Vanilla fades the weather out over 100 ticks.
		new Step(120, "clear weather", mc -> shot(mc, "3_platform_clear")),
		new Step(5, "look up", mc -> mc.player.setXRot(-60.0F)),
		new Step(10, "the sky", mc -> shot(mc, "4_sky")),
		new Step(5, "to the top", mc -> {
			command(mc, "setblock 0 510 2 minecraft:stone");
			command(mc, "item replace entity @s weapon.mainhand with minecraft:gold_block");
			command(mc, "tp @s 0.5 510 0.5 0 30");
		}),
		new Step(40, "place at the top", mc -> place(mc, new BlockPos(0, 510, 2), Direction.UP)),
		new Step(20, "the top", mc -> {
			gold(mc, new BlockPos(0, 511, 2));
			shot(mc, "5_top");
			place(mc, new BlockPos(0, 511, 2), Direction.UP);
			command(mc, "setblock 0 -511 2 minecraft:stone");
			command(mc, "tp @s 0.5 -511 0.5 0 30");
		}),
		new Step(40, "place at the bottom", mc -> {
			shot(mc, "6_over_the_top");
			place(mc, new BlockPos(0, -511, 2), Direction.DOWN);
		}),
		new Step(20, "the bottom", mc -> {
			gold(mc, new BlockPos(0, -512, 2));
			shot(mc, "7_bottom");
			command(mc, "execute in minecraft:overworld run tp @s ~ 400 ~ 0 30");
		}),
		new Step(100, "back home", mc -> {
			in(mc, Level.OVERWORLD);
			shot(mc, "8_back");
		}),
		new Step(20, "end", Minecraft::stop)
	);

	private static int step;
	private static int ticks;
	private static int waited;
	private static Screen seen;

	@SubscribeEvent
	public static void onTick(ClientTickEvent.Post event) {
		if (!ENABLED) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.screen != seen) {
			seen = minecraft.screen;
			LOGGER.info("VISIT screen {}", seen == null ? "none" : seen.getClass().getSimpleName() + ", " + seen.getTitle().getString());
			if (seen instanceof BackupConfirmScreen) {
				shot(minecraft, "0_warning");
				// The second button goes on without a backup.
				((Button) seen.children().get(1)).onPress();
			}
		}
		if (step == STEPS.size()) {
			return;
		}
		if (minecraft.level == null || minecraft.player == null) {
			if (++waited == TIMEOUT) {
				LOGGER.error("VISIT FAILED: no world");
				minecraft.stop();
			}
			return;
		}
		minecraft.options.pauseOnLostFocus = false;
		minecraft.player.getAbilities().flying = minecraft.player.getAbilities().mayfly;
		if (++ticks >= STEPS.get(step).ticks()) {
			ticks = 0;
			Step now = STEPS.get(step++);
			LOGGER.info("VISIT {}", now.name());
			now.action().run(minecraft);
		}
	}

	private static void command(Minecraft minecraft, String command) {
		minecraft.player.connection.sendCommand(command);
	}

	private static void shot(Minecraft minecraft, String name) {
		Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.getMainRenderTarget(), message -> {});
	}

	/** Clicks like a player, so that the client and the server both judge the height. */
	private static void place(Minecraft minecraft, BlockPos on, Direction face) {
		Vec3 hit = Vec3.atCenterOf(on).relative(face, 0.5);
		LOGGER.info("VISIT placed on {} of {}: {}", face, on,
			minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, on, false)));
	}

	private static void gold(Minecraft minecraft, BlockPos pos) {
		check(minecraft.level.getBlockState(pos).is(Blocks.GOLD_BLOCK), "a block at Y " + pos.getY() + ": " + minecraft.level.getBlockState(pos));
	}

	private static void in(Minecraft minecraft, ResourceKey<Level> level) {
		check(minecraft.level.dimension() == level, "in " + minecraft.level.dimension().location() + " at " + minecraft.player.position());
	}

	private static void check(boolean good, String what) {
		if (good) {
			LOGGER.info("VISIT OK {}", what);
		} else {
			LOGGER.error("VISIT FAILED {}", what);
		}
	}

	private SpaceVisit() {
	}
}
