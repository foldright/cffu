# Migrating from `CompletableFuture` to `Cffu`

[Documentation](../README.md) · [中文](migration.zh-CN.md)

To conveniently and naturally use the enhanced features and methods of the `cffu` library,
you can migrate existing code that uses the `CompletableFuture` class to the `Cffu` class.

## If you can modify code that uses `CompletableFuture`

Migrating to the `Cffu` class involves two simple changes:

- In type declaration places, change the `CompletableFuture` class to the `Cffu` class
- In `CompletableFuture` static method call places, change the class name `CompletableFuture` to a `cffuFactory` instance

> The reason this migration is possible is that:
>
> - All instance methods of the `CompletableFuture` class are implemented
    in the `Cffu` class with the same method signatures and functionality
> - All static methods of the `CompletableFuture` class are implemented
    in the `CffuFactory` class with the same method signatures and functionality

## If you cannot modify code that uses `CompletableFuture` (such as `CF` returned from external libraries)

Use the [`CffuFactory.toCffu(CompletionStage)` method](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CffuFactory.html#toCffu(java.util.concurrent.CompletionStage))
to convert `CompletableFuture` or `CompletionStage` to `Cffu` type.
