package gr1mly4memes.felt.mixin.core.core.dispenser;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import gr1mly4memes.felt.mod.util.TreeCapture;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.core.dispenser.GrowPlantDispenseBehavior;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GrowPlantDispenseBehavior.class)
public abstract class GrowPlantDispenseBehaviorMixin {
    @WrapMethod(method = "execute")
    private DispenseResult felt$dispenseBoneMeal(BlockSource source, ItemStack stack, Operation<DispenseResult> original) {
        var target = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
        var result = CraftEventFactory.handleBlockDispenseEvent(source, target, stack, (DispenseBehavior) this);
        if (result != null) {
            return result;
        }
        return TreeCapture.dispenseBoneMeal(source.level(), target, () -> original.call(source, stack));
    }
}
