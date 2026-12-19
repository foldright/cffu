package io.foldright.demo;

import io.foldright.cffu2.CffuFactory;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Homepage Quick Start example.
 * <p>
 * Run by maven: {@code
 * mvn -pl cffu-core test-compile exec:exec -Dexec.mainClass=io.foldright.demo.QuickStart
 * }
 */
public class QuickStart {
    public static void main(String[] args) {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CffuFactory factory = CffuFactory.builder(pool).build();
            System.out.println(factory.mSupplyFailFastAsync(() -> 21, () -> 42).join());
            // [21, 42]
        } finally {
            pool.shutdown();
        }
    }
}
