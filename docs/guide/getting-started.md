# Choosing a `cffu` usage mode

[Documentation](../README.md) · [中文](getting-started.zh-CN.md)

[Dependencies](dependencies.md) · [Quick start](../../README.md#quick-start)

## `Cffu` (recommended)

Compared to calling static methods of the `CompletableFutureUtils` utility class:

- Using the `Cffu` class is like using `CompletableFuture`, with new features as instance methods
  of the `Cffu` class, which can be called naturally and conveniently
  - The `Cffu` class to the `CompletableFuture` utility class `CompletableFutureUtils`
    is like Guava's `FluentFuture` to the `ListenableFuture` utility class `Futures`
- The `Java` language doesn't support extending methods on existing classes
  (`CompletableFuture`), so a new wrapper class (`Cffu`) is needed

[`CffuDemo.java`](../../demos/cffu-demo/src/main/java/io/foldright/demo/cffu2/CffuDemo.java)

## `CompletableFutureUtils`

If you don't want to introduce a new class (`Cffu` class) to your project and feel that
this adds complexity, you can completely use the `cffu` library as a utility class:

- Utility methods for optimizing `CompletableFuture` usage are widespread in business projects
- `CompletableFutureUtils` provides a series of practical, efficient, safe, and reliable utility methods
- Some `cffu` features are not provided in this usage mode (and no suitable implementation approach has been found)\
  Such as support for setting default business thread pools and forbidding `obtrude` methods

[`CompletableFutureUtilsDemo.java`](../../demos/cffu-demo/src/main/java/io/foldright/demo/cffu2/CompletableFutureUtilsDemo.java)

[Migrating to `Cffu`](migration.md)
