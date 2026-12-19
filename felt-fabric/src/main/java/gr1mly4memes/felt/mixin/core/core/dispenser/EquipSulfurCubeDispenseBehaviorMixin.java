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
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.dispenser.EquipSulfurCubeDispenseBehavior;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.cubemob.SulfurCube;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.craftbukkit.inventory.CraftItemStack;

@Mixin(EquipSulfurCubeDispenseBehavior.class)
public abstract class EquipSulfurCubeDispenseBehaviorMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/monster/cubemob/SulfurCube;equipItem(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean felt$dispenseToCube(SulfurCube cube, ItemStack stack, Operation<Boolean> equip,
            @Local(argsOnly = true) BlockSource source, @Local BlockPos target,
            @Cancellable CallbackInfoReturnable<DispenseResult> cir) {
        if (cube.isBaby() || cube.isPrimed()
            || (cube.hasBodyItem() && stack.is(cube.getItemBySlot(EquipmentSlot.BODY).getItem()))) {
            return false;
        }
        var event = CraftEventFactory.handleBlockDispenseEventInspectable(source, target, stack, (DispenseBehavior) this);
        if (event.result != null) {
            cir.setReturnValue(event.result);
            return false;
        }
        return equip.call(cube, CraftItemStack.asNMSCopy(event.getItem()));
    }
}
