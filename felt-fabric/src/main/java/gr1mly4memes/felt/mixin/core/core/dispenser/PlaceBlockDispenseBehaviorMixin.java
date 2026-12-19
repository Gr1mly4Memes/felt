package gr1mly4memes.felt.mixin.core.core.dispenser;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.llamalad7.mixinextras.sugar.Local;
import gr1mly4memes.felt.mod.server.block.DispenseReplacement;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.core.dispenser.PlaceBlockDispenseBehavior;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.block.DispenserBlock;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.util.CraftVector;
import org.bukkit.event.block.BlockDispenseEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlaceBlockDispenseBehavior.class)
public abstract class PlaceBlockDispenseBehaviorMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/BlockItem;place(Lnet/minecraft/world/item/context/BlockPlaceContext;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult felt$placeSelectedBlock(BlockItem item, BlockPlaceContext context,
            Operation<InteractionResult> original, @Local(argsOnly = true) BlockSource source,
            @Local(argsOnly = true) ItemStack dispensed, @Cancellable CallbackInfoReturnable<DispenseResult> cir) {
        var direction = source.state().getValue(DispenserBlock.FACING);
        var position = source.pos().relative(direction);
        var event = new BlockDispenseEvent(CraftBlock.at(source.level(), source.pos()),
            CraftItemStack.asBukkitCopy(dispensed.copyWithCount(1)), CraftVector.toBukkit(position));
        if (!event.callEvent()) {
            cir.setReturnValue(DispenseResult.stoppingFailure());
            return InteractionResult.PASS;
        }
        var selected = CraftItemStack.asNMSCopy(event.getItem());
        var redirect = DispenseReplacement.redirect(source, dispensed, selected);
        if (redirect != null || !(selected.getItem() instanceof BlockItem selectedBlock)) {
            cir.setReturnValue(redirect == null ? DispenseResult.stoppingFailure() : redirect);
            return InteractionResult.PASS;
        }
        var selectedContext = new DirectionalPlaceContext(source.level(), position, direction, selected, context.getClickedFace());
        var result = original.call(selectedBlock, selectedContext);
        if (result.consumesAction()) {
            dispensed.shrink(1);
        }
        return result;
    }
}
