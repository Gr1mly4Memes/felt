package gr1mly4memes.felt.mixin.core.core.dispenser;

import gr1mly4memes.felt.mod.server.block.DispenseReplacement;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.core.dispenser.SpawnTNTDispenseBehavior;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gamerules.GameRules;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.util.CraftVector;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.util.Vector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(SpawnTNTDispenseBehavior.class)
public abstract class SpawnTntDispenseBehaviorMixin {
    /**
     * @author Felt
     * @reason Preserve Paper's dispense event and item consumption for the new TNT behavior.
     */
    @Overwrite
    public DispenseResult execute(BlockSource source, ItemStack dispensed) {
        var level = source.level();
        if (!level.getGameRules().get(GameRules.TNT_EXPLODES)) {
            return DispenseResult.failure();
        }
        var target = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
        var original = CraftItemStack.asBukkitCopy(dispensed.copyWithCount(1));
        var event = new BlockDispenseEvent(CraftBlock.at(level, source.pos()), original.clone(),
            new Vector(target.getX() + 0.5, target.getY(), target.getZ() + 0.5));
        if (!event.callEvent()) {
            return DispenseResult.stoppingFailure();
        }
        if (!event.getItem().equals(original)) {
            var redirect = DispenseReplacement.redirect(source, dispensed, CraftItemStack.asNMSCopy(event.getItem()));
            if (redirect != null) {
                return redirect;
            }
        } else {
            dispensed.shrink(1);
        }
        var position = event.getVelocity();
        var tnt = new PrimedTnt(level, position.getX(), position.getY(), position.getZ(), null);
        level.addFreshEntity(tnt);
        level.playSound(null, tnt.getX(), tnt.getY(), tnt.getZ(), SoundEvents.TNT_PRIMED, SoundSource.BLOCKS);
        level.gameEvent(null, GameEvent.ENTITY_PLACE, CraftVector.toBlockPos(position));
        return DispenseResult.success(dispensed);
    }
}
