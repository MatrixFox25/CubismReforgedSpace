package dev.cubismspace.ship.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.cubismspace.ship.Crew;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

/** There is no event for whether a player has room to stand up. */
@Mixin(Player.class)
public abstract class CrewPlayerMixin {
	@WrapMethod(method = "canPlayerFitWithinBlocksAndEntitiesWhen")
	private boolean cubismspace$fitOnDeck(Pose pose, Operation<Boolean> original) {
		Boolean fits = Crew.fits((Player) (Object) this, pose);
		return fits == null ? original.call(pose) : fits;
	}
}
