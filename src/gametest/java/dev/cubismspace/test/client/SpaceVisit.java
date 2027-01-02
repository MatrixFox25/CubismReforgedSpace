package dev.cubismspace.test.client;

import dev.cubismspace.Space;
import dev.cubismspace.test.CubismSpaceTest;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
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
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A scripted visit to space by {@code ./gradlew runSpaceVisit}, in the world of {@code -Pworld=<save>} or on the server of
 * {@code -Pjoin=<address>}. The player has to be allowed to use commands. It writes screenshots to read, and lines that start
 * with {@code VISIT} to the log. {@code -Pvisit=float} checks weightlessness for some minutes as a survival player, and
 * {@code -Pvisit=again} goes on from there, after a restart of the server. {@code -Pvisit=faces} flies to space and back over
 * each face of the planet, and {@code -Pvisit=elytra} goes there as a survival player and falls home. All of these need a server
 * without allow-flight. {@code -Pvisit=picture} takes pictures of the planet from space, {@code -Pvisit=sides} from both
 * sides of a portal, {@code -Pvisit=built} of a tower and a lake that it builds, {@code -Pvisit=up} on the way up, and
 * {@code -Pvisit=east} of the east face after a stay there. {@code -Pvisit=distant} leaves out the stay.
 * {@code -Pvisit=reload} reloads the resources and the world while in space, and {@code -Pvisit=cost} measures frames.
 * With {@code -Pships}, {@code -Pvisit=deck} stands, walks and builds on the decks of ships, see {@link DeckSteps}, and
 * {@code -Pvisit=watch} looks at one from outside, see {@link WatchSteps}.
 */
@EventBusSubscriber(modid = CubismSpaceTest.MOD_ID, value = Dist.CLIENT)
public final class SpaceVisit {
	private static final String VISIT = System.getProperty("cubismspace.visit");
	static final Logger LOGGER = LoggerFactory.getLogger("cubismspace-visit");
	private static final int TIMEOUT = 1200;

	/** A step runs when its number of ticks has passed since the one before. With a condition, it runs when that is met, and the ticks are the limit. */
	record Step(int ticks, @Nullable Predicate<Minecraft> until, String name, Consumer<Minecraft> action) {
		Step(int ticks, String name, Consumer<Minecraft> action) {
			this(ticks, null, name, action);
		}
	}

	private static final List<Step> LOOK = List.of(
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

	private static final int TWO_MINUTES = 2400;
	private static double startY;

	private static final List<Step> FLOAT = List.of(
		new Step(100, "home", mc -> {
			mc.options.hideGui = true;
			command(mc, "gamerule doImmediateRespawn true");
			command(mc, "weather clear");
			command(mc, "time set 6000");
			command(mc, "gamemode survival");
			command(mc, "effect give @s minecraft:regeneration infinite 4 true");
			command(mc, "execute in cubismspace:space run tp @s 0.5 100 0.5 0 0");
		}),
		new Step(60, "in space", mc -> {
			in(mc, Space.LEVEL);
			command(mc, "summon minecraft:pig -1.5 100 5.5");
			command(mc, "summon minecraft:item 0.5 100 4.5 {Item:{id:\"minecraft:diamond\",count:1}}");
			command(mc, "summon minecraft:arrow 1.5 101 4.5");
			command(mc, "summon minecraft:falling_block 2.5 100 5.5 {BlockState:{Name:\"minecraft:red_sand\"},Time:1}");
			command(mc, "setblock -3 100 5 minecraft:sand");
			startY = mc.player.getY();
		}),
		new Step(200, "after ten seconds", mc -> shot(mc, "a_floating")),
		new Step(TWO_MINUTES, "after two minutes in space", mc -> {
			check(mc.player.getY() == startY, "still at Y " + mc.player.getY());
			mc.options.keyJump.setDown(true);
		}),
		new Step(40, "jump for two seconds", mc -> {
			check(mc.player.getY() > startY + 5.0, "up to Y " + mc.player.getY());
			mc.options.keyJump.setDown(false);
			mc.options.keyShift.setDown(true);
		}),
		new Step(80, "sneak for four seconds", mc -> {
			check(mc.player.getY() < startY, "down to Y " + mc.player.getY());
			mc.options.keyShift.setDown(false);
			command(mc, "effect clear @s");
			command(mc, "tp @s 0.5 -700 0.5");
		}),
		new Step(100, "under the world", mc -> {
			check(Math.abs(mc.player.getY() + 700.0) < 30.0 && mc.player.getHealth() == mc.player.getMaxHealth(),
				"at Y " + mc.player.getY() + " with health " + mc.player.getHealth());
			// In the coordinates of the cube this is beside the planet, in the space of Cubism.
			command(mc, "execute in minecraft:overworld run tp @s 2000 0 0 90 0");
		}),
		new Step(60, "near space", mc -> {
			in(mc, Level.OVERWORLD);
			shot(mc, "b_near_space");
		}),
		new Step(TWO_MINUTES, "after two minutes in near space", mc -> {
			check(mc.player.getX() < -1_000_000.0, "still in near space at " + mc.player.position());
			command(mc, "execute in minecraft:overworld run tp @s ~ 420 ~");
			command(mc, "execute in minecraft:overworld run tp @s 40 420 40");
			startY = Double.NaN;
		}),
		new Step(30, "over the ground", mc -> startY = mc.player.getY()),
		new Step(20, "falling", mc -> {
			check(mc.player.getY() < startY - 5.0, "fell from Y " + startY + " to " + mc.player.getY());
			command(mc, "kill @s");
		}),
		new Step(100, "back after death at home", SpaceVisit::normalJump),
		new Step(20, "landed", mc -> {
			check(mc.player.onGround(), "on the ground at Y " + mc.player.getY());
			command(mc, "execute in cubismspace:space run tp @s 0.5 100 0.5 0 0");
		}),
		new Step(60, "log out in space", mc -> {
			in(mc, Space.LEVEL);
			mc.stop();
		})
	);

	private static final List<Step> AGAIN = List.of(
		new Step(100, "after the restart", mc -> {
			in(mc, Space.LEVEL);
			check(Math.abs(mc.player.getY() - 100.0) < 0.1, "still at Y " + mc.player.getY());
			mc.options.hideGui = true;
			mc.player.setXRot(20.0F);
		}),
		new Step(10, "what was left behind", mc -> {
			shot(mc, "c_after_restart");
			command(mc, "data get entity @e[type=minecraft:pig,limit=1,sort=nearest] Pos");
			command(mc, "kill @s");
		}),
		new Step(100, "back after death in space", mc -> {
			in(mc, Level.OVERWORLD);
			normalJump(mc);
		}),
		new Step(20, "landed", mc -> {
			check(mc.player.onGround(), "on the ground at Y " + mc.player.getY());
			mc.stop();
		})
	);

	private static final List<Step> STEPS = switch (String.valueOf(VISIT)) {
		case "float" -> FLOAT;
		case "again" -> AGAIN;
		case "faces" -> TripSteps.faces();
		case "elytra" -> TripSteps.elytra();
		case "picture" -> PictureSteps.steps();
		case "built" -> PictureSteps.built();
		case "up" -> PictureSteps.up();
		case "cost" -> CostSteps.steps();
		case "reload" -> PictureSteps.reload();
		case "east" -> PictureSteps.east(true);
		case "distant" -> PictureSteps.east(false);
		case "portal" -> PortalSteps.steps(Integer.getInteger("cubismspace.visit.times", 2));
		case "line" -> PortalLooks.lines();
		case "portalcost" -> PortalLooks.cost();
		case "setting" -> PortalLooks.setting();
		case "other" -> PortalLooks.other();
		case "ground" -> PortalLooks.ground();
		case "deck" -> DeckSteps.steps();
		case "watch" -> WatchSteps.steps();
		case "sides" -> PictureSteps.sides();
		default -> LOOK;
	};

	private static int step;
	private static int ticks;
	private static int waited;
	private static Screen seen;

	@SubscribeEvent
	public static void onTick(ClientTickEvent.Post event) {
		if (VISIT == null) {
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
		// The trips land, which ends the flight, and start it again by themselves.
		if (!"faces".equals(VISIT) && !"elytra".equals(VISIT) && !PortalSteps.falls) {
			minecraft.player.getAbilities().flying = minecraft.player.getAbilities().mayfly;
		}
		PortalSteps.tick(minecraft);
		Step now = STEPS.get(step);
		boolean late = ++ticks >= now.ticks();
		if (late || now.until() != null && now.until().test(minecraft)) {
			if (late && now.until() != null) {
				LOGGER.error("VISIT FAILED: waited {} ticks for \"{}\", at {} in {}", ticks, now.name(), minecraft.player.position(), minecraft.level.dimension().location());
			}
			LOGGER.info("VISIT {} after {} ticks", now.name(), ticks);
			ticks = 0;
			step++;
			now.action().accept(minecraft);
		}
	}

	/** The jump on the ground of someone with the normal gravity, who is down again in a second. */
	private static void normalJump(Minecraft minecraft) {
		check(minecraft.player.onGround() && minecraft.player.getGravity() == 0.08, "gravity " + minecraft.player.getGravity());
		minecraft.player.jumpFromGround();
	}

	static void command(Minecraft minecraft, String command) {
		minecraft.player.connection.sendCommand(command);
	}

	static void shot(Minecraft minecraft, String name) {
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

	static void in(Minecraft minecraft, ResourceKey<Level> level) {
		check(minecraft.level.dimension() == level, "in " + minecraft.level.dimension().location() + " at " + minecraft.player.position());
	}

	static void check(boolean good, String what) {
		if (good) {
			LOGGER.info("VISIT OK {}", what);
		} else {
			LOGGER.error("VISIT FAILED {}", what);
		}
	}

	private SpaceVisit() {
	}
}
