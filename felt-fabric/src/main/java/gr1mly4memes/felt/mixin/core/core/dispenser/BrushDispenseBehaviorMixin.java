package gr1mly4memes.felt.mixin.core.core.dispenser;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import gr1mly4memes.felt.mod.server.block.DispenserBlockHooks;
import net.minecraft.core.dispenser.BrushArmadilloDispenseBehavior;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.armadillo.Armadillo;

@Mixin(BrushArmadilloDispenseBehavior.class)
public abstract class BrushDispenseBehaviorMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/animal/armadillo/Armadillo;brushOffScute(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean felt$beforeBrushing(Armadillo armadillo, Entity actor, ItemStack brush, Operation<Boolean> original,
            @Local(argsOnly = true) BlockSource source, @Cancellable CallbackInfoReturnable<DispenseResult> cir) {
        if (armadillo.isBaby()) {
            return false;
        }
        var selection = DispenserBlockHooks.selectEquipment(source, brush, armadillo, DispenseResult.stoppingFailure());
        if (selection.result() != null) {
            cir.setReturnValue(selection.result());
            return false;
        }
        return original.call(armadillo, actor, brush);
    }
}
