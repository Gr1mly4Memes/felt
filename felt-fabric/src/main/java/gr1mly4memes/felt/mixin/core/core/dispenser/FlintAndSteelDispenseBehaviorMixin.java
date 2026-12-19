package gr1mly4memes.felt.mixin.core.core.dispenser;

import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.core.dispenser.IgniteDispenseBehavior;
import net.minecraft.world.entity.monster.cubemob.SulfurCube;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.block.TNTPrimeEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(IgniteDispenseBehavior.class)
public abstract class FlintAndSteelDispenseBehaviorMixin {
    /**
     * @author Felt
     * @reason Fire Paper events at each successful ignition path before modifying the world.
     */
    @Overwrite
    public DispenseResult execute(BlockSource source, ItemStack dispensed) {
        var level = source.level();
        var facing = source.state().getValue(DispenserBlock.FACING);
        var target = source.pos().relative(facing);
        var state = level.getBlockState(target);
        var cubes = level.getEntitiesOfClass(SulfurCube.class, new AABB(target), SulfurCube::canExplode);
        boolean placeFire = BaseFireBlock.canBePlacedAt(level, target, facing);
        boolean lightBlock = CampfireBlock.canLight(state) || CandleBlock.canLight(state) || CandleCakeBlock.canLight(state);
        boolean primeBlock = state.getBlock() instanceof TntBlock && level.getGameRules().get(GameRules.TNT_EXPLODES);
        if (cubes.isEmpty() && !placeFire && !lightBlock && !primeBlock) {
            return DispenseResult.failure();
        }

        var result = CraftEventFactory.handleBlockDispenseEvent(source, target, dispensed, (DispenseBehavior) this);
        if (result != null) {
            return result;
        }
        if (!cubes.isEmpty() && cubes.getFirst().primeTime(false)) {
            // The cube consumed the ignition.
        } else if (placeFire) {
            if (!CraftEventFactory.callBlockIgniteEvent(level, target, source.pos()).isCancelled()) {
                level.setBlockAndUpdate(target, BaseFireBlock.getState(level, target));
                level.gameEvent(null, GameEvent.BLOCK_PLACE, target);
            }
        } else if (lightBlock) {
            level.setBlockAndUpdate(target, state.setValue(BlockStateProperties.LIT, true));
            level.gameEvent(null, GameEvent.BLOCK_CHANGE, target);
        } else if (primeBlock
            && CraftEventFactory.callTNTPrimeEvent(level, target, TNTPrimeEvent.PrimeCause.DISPENSER, null, source.pos())
            && TntBlock.prime(level, target, null, dispensed)) {
            level.removeBlock(target, false);
        } else {
            return DispenseResult.failure();
        }
        dispensed.hurtAndBreak(1, level, null, ignored -> {});
        return DispenseResult.success(dispensed);
    }
}
