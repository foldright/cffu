package io.foldright.cffu2.spi;

import edu.umd.cs.findbugs.annotations.NonNull;
import io.foldright.cffu2.CffuFactory;
import io.foldright.cffu2.CffuFactoryBuilder;
import org.jetbrains.annotations.ApiStatus;

import java.util.concurrent.Executor;


/**
 * An SPI for wrapping the executor when {@link CffuFactoryBuilder}
 * {@link CffuFactoryBuilder#build() build} {@link CffuFactory}.
 *
 * @see CffuFactory#builder(Executor)
 * @see CffuFactoryBuilder#build()
 */
@ApiStatus.OverrideOnly
@FunctionalInterface
public interface ExecutorWrapperProvider {
    /**
     * Returns the executor wrapper of the supplied executor.
     */
    @NonNull
    Executor wrap(@NonNull Executor executor);
}
