# Migrating from `CompletableFuture` to `Cffu`

[Documentation](../README.md) · [中文](migration.zh-CN.md)

To conveniently and naturally use the enhanced features and methods of the `cffu` library,
you can migrate existing code that uses the `CompletableFuture` class to the `Cffu` class.

## If you can modify code that uses `CompletableFuture`

Migrating to the `Cffu` class involves two simple changes:

- In type declaration places, change the `CompletableFuture` class to the `Cffu` class
- In `CompletableFuture` static method call places, change the class name `CompletableFuture` to a `cffuFactory` instance

These two replacements cover the common case. Most instance methods of `CompletableFuture` exist on `Cffu`, and most static methods exist on `CffuFactory`, with corresponding signatures. The exceptions below change how migrated code must be written:

- `new CompletableFuture<>()` maps to [`factory.newIncompleteCffu()`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CffuFactory.html#newIncompleteCffu()). `Cffu` has no public constructor for an incomplete stage.
- The safe timeout methods [`Cffu.orTimeout`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/BaseCffu.html#orTimeout(long,java.util.concurrent.TimeUnit)) / [`Cffu.completeOnTimeout`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/BaseCffu.html#completeOnTimeout(java.lang.Object,long,java.util.concurrent.TimeUnit)) and [`cffuOrTimeout`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#cffuOrTimeout(F,long,java.util.concurrent.TimeUnit)) / [`cffuCompleteOnTimeout`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#cffuCompleteOnTimeout(F,T,long,java.util.concurrent.TimeUnit)) apply the timeout to the underlying future and **return a new stage**. Callers must continue from the returned value. JDK `orTimeout` / `completeOnTimeout` return the same future.

## If you cannot modify code that uses `CompletableFuture` (such as `CF` returned from external libraries)

Use the [`CffuFactory.toCffu(CompletionStage)` method](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CffuFactory.html#toCffu(java.util.concurrent.CompletionStage))
to convert `CompletableFuture` or `CompletionStage` to `Cffu` type.
