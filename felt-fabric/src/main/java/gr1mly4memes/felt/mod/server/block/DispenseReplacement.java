package gr1mly4memes.felt.mod.server.block;

import java.util.List;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import org.jetbrains.annotations.Nullable;

public final class DispenseReplacement implements AutoCloseable {
    private static final ThreadLocal<DispenseReplacement> ACTIVE = new ThreadLocal<>();

    private final DispenseReplacement previous;
    private final BlockSource source;
    private final List<DispenseBehavior> original;
    private List<DispenseBehavior> replacementBehaviors;
    private ItemStack replacement;

    private DispenseReplacement(BlockSource source, ItemStack stack) {
        this.previous = ACTIVE.get();
        this.source = source;
        this.original = behaviors(source, stack);
        ACTIVE.set(this);
    }

    public static DispenseReplacement open(BlockSource source, ItemStack stack) {
        return new DispenseReplacement(source, stack);
    }

    public static @Nullable DispenseBehavior.DispenseResult redirect(BlockSource source, ItemStack original, ItemStack replacement) {
        var currentBehaviors = behaviors(source, original);
        var replacementBehaviors = behaviors(source, replacement);
        if (currentBehaviors.equals(replacementBehaviors)) {
            return null;
        }
        var scope = ACTIVE.get();
        if (scope != null && scope.source == source) {
            scope.replacementBehaviors = replacementBehaviors;
            scope.replacement = replacement;
        } else if (!replacement.isEmpty()) {
            DispenseBehavior.dispense(replacementBehaviors, source, replacement);
        }
        return DispenseBehavior.DispenseResult.stoppingFailure();
    }

    public boolean apply() {
        if (this.replacement == null) {
            return false;
        }
        if (!this.replacement.isEmpty()) {
            for (var frame = this; frame != null && frame.source == this.source; frame = frame.previous) {
                if (frame.original.equals(this.replacementBehaviors)) {
                    return true;
                }
            }
            DispenseBehavior.dispense(this.replacementBehaviors, this.source, this.replacement);
        }
        return true;
    }

    private static List<DispenseBehavior> behaviors(BlockSource source, ItemStack stack) {
        var dispenser = (DispenserBlock) source.state().getBlock();
        return dispenser.getDispenseMethods(source.level(), stack);
    }

    @Override
    public void close() {
        if (this.previous == null) {
            ACTIVE.remove();
        } else {
            ACTIVE.set(this.previous);
        }
    }
}
