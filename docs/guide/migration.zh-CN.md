# 从 `CompletableFuture` 迁移到 `Cffu`

[中文文档](../../README_CN.md) · [English](migration.md)

为了方便自然地使用`cffu`库的增强功能与方法，可以迁移使用`CompletableFuture`类的已有代码到`Cffu`类。

## 如果可以修改使用`CompletableFuture`的代码

迁移到`Cffu`类，包含2步简单的修改：

- 在类型声明地方，将`CompletableFuture`类改成`Cffu`类
- 在`CompletableFuture`静态方法调用的地方，将类名`CompletableFuture`改成`cffuFactory`实例

这两步覆盖常见情况。`CompletableFuture`的多数实例方法在`Cffu`上有对应实现，多数静态方法在`CffuFactory`上有对应实现。下面这些例外会改变迁移后的写法：

- `new CompletableFuture<>()`对应[`factory.newIncompleteCffu()`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CffuFactory.html#newIncompleteCffu())。`Cffu`没有用于创建未完成 stage 的公开构造函数。
- 安全超时方法[`Cffu.orTimeout`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/BaseCffu.html#orTimeout(long,java.util.concurrent.TimeUnit)) / [`Cffu.completeOnTimeout`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/BaseCffu.html#completeOnTimeout(java.lang.Object,long,java.util.concurrent.TimeUnit))以及[`cffuOrTimeout`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#cffuOrTimeout(F,long,java.util.concurrent.TimeUnit)) / [`cffuCompleteOnTimeout`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#cffuCompleteOnTimeout(F,T,long,java.util.concurrent.TimeUnit))会把超时作用在底层 future 上，并且**返回一个新的 stage**。调用方必须从返回值继续后续操作。JDK 的`orTimeout` / `completeOnTimeout`返回的是同一个 future。

## 如果不能修改使用`CompletableFuture`的代码（如在外部库中返回的`CF`）

使用[`CffuFactory.toCffu(CompletionStage)`方法](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CffuFactory.html#toCffu(java.util.concurrent.CompletionStage))，将`CompletableFuture`或`CompletionStage`转换成`Cffu`类型。
