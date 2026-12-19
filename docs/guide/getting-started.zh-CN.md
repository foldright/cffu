# `cffu` 的两种使用方式

[中文文档](../../README_CN.md) · [English](getting-started.md)

[库依赖](dependencies.md) · [快速开始](../../README_CN.md#快速开始)

## `Cffu`（推荐）

相比调用`CompletableFutureUtils`工具类的静态方法，

- 使用`Cffu`类就像使用`CompletableFuture`一样，新功能作为`Cffu`类的实例方法，可以自然方便地调用
  - `Cffu`类之于`CompletableFuture`的工具类`CompletableFutureUtils`，就像`Guava`的`FluentFuture`之于`ListenableFuture`的工具类`Futures`
- `Java`语言不支持在已有类（`CompletableFuture`）上扩展方法，所以需要一个新的包装类（`Cffu`）

[`CffuDemo.java`](../../demos/cffu-demo/src/main/java/io/foldright/demo/cffu2/CffuDemo.java)

## `CompletableFutureUtils`

如果你不想在项目中引入新类（`Cffu`类）、觉得这样增加了复杂性的话，完全可以将`cffu`库作为一个工具类来用：

- 优化`CompletableFuture`使用的工具方法在业务项目中很常见
- `CompletableFutureUtils`提供了一系列实用高效安全可靠的工具方法
- 这种使用方式有些`cffu`功能没有提供（也没有想到合适的实现方案）\
  如支持设置缺省的业务线程池、禁止强制篡改

[`CompletableFutureUtilsDemo.java`](../../demos/cffu-demo/src/main/java/io/foldright/demo/cffu2/CompletableFutureUtilsDemo.java)

[迁移到 `Cffu`](migration.zh-CN.md)
