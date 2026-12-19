package gr1mly4memes.felt.mod.server.block;

import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior.DispenseResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.event.block.BlockDispenseArmorEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import java.util.function.BooleanSupplier;

public final class DispenserBlockHooks {
    private static final ThreadLocal<BlockSource> SOURCE = new ThreadLocal<>();

    private DispenserBlockHooks() {}

    public static BlockSource currentSource() {
        return SOURCE.get();
    }

    public static boolean withSource(BlockSource source, BooleanSupplier action) {
        var previous = SOURCE.get();
        SOURCE.set(source);
        try {
            return action.getAsBoolean();
        } finally {
            if (previous == null) {
                SOURCE.remove();
            } else {
                SOURCE.set(previous);
            }
        }
    }

    public static DispenseSelection selectDispensedItem(BlockSource source, ItemStack stack, Vector velocity) {
        var item = CraftItemStack.asBukkitCopy(stack.copyWithCount(1));
        var event = new BlockDispenseEvent(CraftBlock.at(source.level(), source.pos()), item.clone(), velocity);
        return select(source, stack, item, event, DispenseResult.stoppingFailure());
    }

    public static DispenseSelection selectEquipment(BlockSource source, ItemStack stack, LivingEntity target,
                                                     DispenseResult cancelled) {
        var item = CraftItemStack.asBukkitCopy(stack.isDamageableItem() ? stack : stack.copyWithCount(1));
        var event = new BlockDispenseArmorEvent(CraftBlock.at(source.level(), source.pos()), item.clone(),
            (org.bukkit.entity.LivingEntity) target.getBukkitEntity());
        return select(source, stack, item, event, cancelled);
    }

    private static DispenseSelection select(BlockSource source, ItemStack stack, org.bukkit.inventory.ItemStack initial,
                                            BlockDispenseEvent event, DispenseResult cancelled) {
        if (!event.callEvent()) {
            return new DispenseSelection(event, ItemStack.EMPTY, false, cancelled);
        }
        var selected = CraftItemStack.asNMSCopy(event.getItem());
        boolean unchanged = initial.equals(event.getItem());
        return new DispenseSelection(event, selected, unchanged,
            unchanged ? null : DispenseReplacement.redirect(source, stack, selected));
    }

    public record DispenseSelection(BlockDispenseEvent event, ItemStack item, boolean consumeOriginal,
                                     @Nullable DispenseResult result) {}
}
