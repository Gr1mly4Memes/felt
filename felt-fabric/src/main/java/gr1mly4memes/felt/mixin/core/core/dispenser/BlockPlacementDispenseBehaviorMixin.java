package gr1mly4memes.felt.mixin.core.core.dispenser;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.core.dispenser.SpawnGolemFromCarvedPumpkinDispenseBehavior;
import net.minecraft.core.dispenser.SpawnWitherFromWitherSkeletonSkullDispenseBehavior;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({SpawnGolemFromCarvedPumpkinDispenseBehavior.class, SpawnWitherFromWitherSkeletonSkullDispenseBehavior.class})
public abstract class BlockPlacementDispenseBehaviorMixin {
    @Inject(method = "execute", at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"),
        @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z")
    }, cancellable = true)
    private void felt$beforeDispensedPlacement(BlockSource source, ItemStack stack, CallbackInfoReturnable<DispenseResult> cir,
                                               @Local BlockPos target) {
        var result = CraftEventFactory.handleBlockDispenseEvent(source, target, stack, (DispenseBehavior) this);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
