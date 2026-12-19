package gr1mly4memes.felt.mixin.core.core.dispenser;

import gr1mly4memes.felt.mod.server.block.DispenseReplacement;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.core.dispenser.SpawnMobDispenseBehavior;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.gameevent.GameEvent;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.util.Vector;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(SpawnMobDispenseBehavior.class)
public abstract class SpawnMobDispenseBehaviorMixin {
    @Shadow @Final private static Logger LOGGER;

    /**
     * @author Felt
     * @reason Let Paper plugins cancel or replace spawn eggs before spawning.
     */
    @Overwrite
    public DispenseResult execute(BlockSource source, ItemStack dispensed) {
        var type = TypedEntityData.getType(dispensed);
        if (type == null) {
            return DispenseResult.failure();
        }
        var original = CraftItemStack.asBukkitCopy(dispensed.copyWithCount(1));
        var event = new BlockDispenseEvent(CraftBlock.at(source.level(), source.pos()), original.clone(), new Vector());
        if (!event.callEvent()) {
            return DispenseResult.stoppingFailure();
        }
        var selected = CraftItemStack.asNMSCopy(event.getItem());
        boolean unchanged = original.equals(event.getItem());
        if (!unchanged) {
            var redirect = DispenseReplacement.redirect(source, dispensed, selected);
            if (redirect != null) {
                return redirect;
            }
            type = TypedEntityData.getType(selected);
            if (type == null) {
                return DispenseResult.stoppingFailure();
            }
        }
        var level = source.level();
        var direction = source.state().getValue(DispenserBlock.FACING);
        try {
            var spawned = type.spawn(level, selected, null, source.pos().relative(direction),
                EntitySpawnReason.DISPENSER, direction != Direction.UP, false);
            if (spawned == null) {
                return DispenseResult.failure();
            }
        } catch (Exception failure) {
            LOGGER.error("Error while dispensing spawn egg from dispenser at {}", source.pos(), failure);
            return DispenseResult.failure();
        }
        if (unchanged) {
            dispensed.shrink(1);
        }
        level.gameEvent(null, GameEvent.ENTITY_PLACE, source.pos());
        return DispenseResult.success(dispensed);
    }
}
