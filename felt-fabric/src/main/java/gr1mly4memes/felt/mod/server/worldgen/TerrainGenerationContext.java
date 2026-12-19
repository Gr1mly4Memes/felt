package gr1mly4memes.felt.mod.server.worldgen;

import java.util.Objects;
import net.minecraft.world.level.Level;

public final class TerrainGenerationContext implements AutoCloseable {
    private static final ThreadLocal<Level> LEVEL = new ThreadLocal<>();

    private final Level previous;

    private TerrainGenerationContext(Level level) {
        this.previous = LEVEL.get();
        LEVEL.set(level);
    }

    public static TerrainGenerationContext open(Level level) {
        return new TerrainGenerationContext(level);
    }

    public static Level currentLevel() {
        return Objects.requireNonNull(LEVEL.get(), "No world is associated with this material rule");
    }

    @Override
    public void close() {
        if (this.previous == null) {
            LEVEL.remove();
        } else {
            LEVEL.set(this.previous);
        }
    }
}
