package gr1mly4memes.felt.mixin.core.core.dispenser;

import gr1mly4memes.felt.mod.server.block.DispenseReplacement;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.core.dispenser.DropItemDispenseBehavior;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.util.CraftVector;
import org.bukkit.event.block.BlockDispenseEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(DropItemDispenseBehavior.class)
public abstract class DropItemDispenseBehaviorMixin {
    /**
     * @author Felt
     * @reason Apply Paper's drop event before consuming the dispenser's item.
     */
    @Overwrite
    public DispenseResult execute(BlockSource source, ItemStack dispensed) {
        var direction = source.state().getValue(DispenserBlock.FACING);
        var position = DispenserBlock.getDispensePosition(source);
        double yOffset = direction.getAxis() == Direction.Axis.Y ? 0.125 : 0.15625;
        var item = dispensed.copyWithCount(1);
        var entity = new ItemEntity(source.level(), position.x(), position.y() - yOffset, position.z(), item);
        var random = source.level().getRandom();
        double speed = random.nextDouble() * 0.1 + 0.2;
        double deviation = 6 * 0.0172275;
        entity.setDeltaMovement(
            random.triangle(direction.getStepX() * speed, deviation),
            random.triangle(0.2, deviation),
            random.triangle(direction.getStepZ() * speed, deviation));

        var event = new BlockDispenseEvent(CraftBlock.at(source.level(), source.pos()),
            CraftItemStack.asBukkitCopy(item), CraftVector.toBukkit(entity.getDeltaMovement()));
        if (!event.callEvent()) {
            return DispenseResult.stoppingFailure();
        }
        var updated = CraftItemStack.asNMSCopy(event.getItem());
        var redirect = DispenseReplacement.redirect(source, item, updated);
        if (redirect != null) {
            return redirect;
        }
        dispensed.shrink(1);
        entity.setItem(updated);
        entity.setDeltaMovement(CraftVector.toVec3(event.getVelocity()));
        source.level().addFreshEntity(entity);
        return DispenseResult.success(dispensed);
    }
}
