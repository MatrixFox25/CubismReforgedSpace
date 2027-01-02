package dev.cubismspace.ship.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.cubismspace.ship.Crew;
import dev.cubismspace.ship.Crewed;
import dev.cubismspace.ship.Footing;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** There is no event around a move, and the pull of a deck is not along an axis of the level. */
@Mixin(Entity.class)
public abstract class CrewEntityMixin implements Crewed {
	@Unique private @Nullable Footing cubismspace$footing;
	@Unique private @Nullable Vec3 cubismspace$gotUp;

	@Override
	public @Nullable Footing cubismspace$footing() {
		return this.cubismspace$footing;
	}

	@Override
	public void cubismspace$setFooting(@Nullable Footing footing) {
		this.cubismspace$footing = footing;
	}

	@Override
	public @Nullable Vec3 cubismspace$gotUp() {
		return this.cubismspace$gotUp;
	}

	@Override
	public void cubismspace$setGotUp(@Nullable Vec3 up) {
		this.cubismspace$gotUp = up;
	}

	@WrapMethod(method = "move")
	private void cubismspace$moveAsCrew(MoverType type, Vec3 by, Operation<Void> original) {
		Crew.move((Entity) (Object) this, by, turned -> original.call(type, turned));
	}

	/** An entity that goes through a portal is made anew in the other level, and it stands there as it stood before. */
	@Inject(method = "restoreFrom", at = @At("TAIL"))
	private void cubismspace$keepFooting(Entity before, CallbackInfo ci) {
		this.cubismspace$footing = ((Crewed) before).cubismspace$footing();
	}

	@Inject(method = "refreshDimensions", at = @At("TAIL"))
	private void cubismspace$keepFeet(CallbackInfo ci) {
		Crew.resized((Entity) (Object) this);
	}
}
