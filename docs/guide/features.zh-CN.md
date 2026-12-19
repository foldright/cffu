# `cffu` 功能介绍

[中文文档](../../README_CN.md) · [English](features.md)

<!-- START doctoc generated TOC please keep comment here to allow auto update -->
<!-- DON'T EDIT THIS SECTION, INSTEAD RE-RUN doctoc TO UPDATE -->

- [缺省业务线程池](#%E7%BC%BA%E7%9C%81%E4%B8%9A%E5%8A%A1%E7%BA%BF%E7%A8%8B%E6%B1%A0)
- [处理指定异常类型](#%E5%A4%84%E7%90%86%E6%8C%87%E5%AE%9A%E5%BC%82%E5%B8%B8%E7%B1%BB%E5%9E%8B)
- [超时控制：`orTimeout` 和 `completeOnTimeout`](#%E8%B6%85%E6%97%B6%E6%8E%A7%E5%88%B6ortimeout-%E5%92%8C-completeontimeout)
- [支持超时的 `join`](#%E6%94%AF%E6%8C%81%E8%B6%85%E6%97%B6%E7%9A%84-join)
- [Java 8 的 Backport](#java-8-%E7%9A%84-backport)
- [其他操作](#%E5%85%B6%E4%BB%96%E6%93%8D%E4%BD%9C)
- [更多功能说明](#%E6%9B%B4%E5%A4%9A%E5%8A%9F%E8%83%BD%E8%AF%B4%E6%98%8E)

<!-- END doctoc generated TOC please keep comment here to allow auto update -->

多个输入的处理方式参见[编排方法与最佳实践](orchestration.zh-CN.md)。

## 缺省业务线程池

`CompletableFuture`未传入`Executor`的`*Async`方法，在公共池能并行执行任务时，使用的缺省线程池是`ForkJoinPool.commonPool()`；业务中使用这个缺省线程池是很危险的❗

Java 8–24：当`ForkJoinPool.getCommonPoolParallelism()`不大于 1 时，每个异步任务会新建一个线程来执行。Java 25+ 始终使用公共池。`LLCF.ASYNC_POOL`使用相同的选择逻辑。

- `ForkJoinPool.commonPool()`差不多是`CPU`个线程，合适执行`CPU`密集的任务；对于业务逻辑，往往有很多等待操作（如网络`IO`、阻塞等待）并不是`CPU`密集的，导致业务处理能力低下 🐌
- `ForkJoinPool`使用的是无界队列；当大流量时任务会堆积，导致内存耗尽服务崩溃 🚨\
  关于这个问题及原因的更多说明可以看看[这篇文章](https://juejin.cn/post/7476755577193824295)

结果就是，在业务逻辑中，调用`CompletableFuture`的`*Async`方法时，几乎每次都要反复传入指定的业务线程池；这让`CompletableFuture`的使用很繁琐易错 🤯❌

另外，当在底层操作回调业务时（如`RPC`回调），不合适或方便为业务提供线程池；使用`Cffu`设置缺省的上层业务指定的线程池既方便又合理安全。\
这个使用场景的更多说明可以看看[CompletableFuture原理与实践 - 4.2.3 异步RPC调用注意不要阻塞IO线程池](https://juejin.cn/post/7098727514725416967#heading-25)

示例代码如下：

```java
CompletableFuture<Integer> result = CompletableFuture.supplyAsync(() -> 21, myBizThreadPool)
        .thenApplyAsync(n -> n * 2, myBizThreadPool);
```

> 完整可运行的Demo代码参见[`NoDefaultExecutorSettingForCompletableFuture.java`](../../cffu-core/src/test/java/io/foldright/demo/NoDefaultExecutorSettingForCompletableFuture.java)。

`Cffu`类支持设置缺省的业务线程池，规避上面的繁琐与危险。示例代码如下：

```java
CffuFactory factory = CffuFactory.builder(myBizThreadPool).build();
Cffu<Integer> result = factory.supplyAsync(() -> 21).thenApplyAsync(n -> n * 2);
```

> 完整可运行的Demo代码参见[`DefaultExecutorSettingForCffu.java`](../../cffu-core/src/test/java/io/foldright/demo/DefaultExecutorSettingForCffu.java)。

## 处理指定异常类型

在业务处理的`try-catch`语句中，`catch`所有异常（`Throwable`）往往不是最佳实践。

类似的，`CompletableFuture#exceptionally`方法，也是处理了所有异常（`Throwable`）；\
应该只处理当前业务自己清楚明确能恢复的具体异常，由外层处理其它的异常；避免掩盖Bug或是错误地处理了自己不能恢复的异常。

`cffu`提供了相应的[`catching*`方法](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#catching(F,java.lang.Class,java.util.function.Function))，支持指定要处理异常类型；相比`CF#exceptionally`方法新加了一个异常类型参数，使用方式类似，不附代码示例。

## 超时控制：`orTimeout` 和 `completeOnTimeout`

`CF#orTimeout()` / `CF#completeOnTimeout()`方法当超时时使用`CF`内部的单线程延迟调度器（Java 25 之前是`ScheduledThreadPoolExecutor`，Java 25 起是`ForkJoinPool`公共池的 delay scheduler）来触发业务逻辑执行，会导致`CF`的超时与延迟执行基础功能失效❗️

因为超时与延迟执行是基础功能，一旦失效会导致：

- 业务功能的正确性问题，设置超时的触发不准延后
- 系统稳定性问题，如线程中等待操作不能返回、其它有依赖的`CF`不能完成、线程池耗尽与内存泄露

`cffu`库提供了超时执行安全的新实现方法：

- [`Cffu#orTimeout()`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/BaseCffu.html#orTimeout(long,java.util.concurrent.TimeUnit))
  / [`Cffu#completeOnTimeout()`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/BaseCffu.html#completeOnTimeout(java.lang.Object,long,java.util.concurrent.TimeUnit))
- [`CFU#cffuOrTimeout()`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#cffuOrTimeout(F,long,java.util.concurrent.TimeUnit))
  / [`CFU#cffuCompleteOnTimeout()`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#cffuCompleteOnTimeout(F,T,long,java.util.concurrent.TimeUnit))

超时发生时，这些方法会把完成动作移交（hand-over）给 executor 执行。要隔离延迟调度线程，executor 必须在其他线程执行该任务。接受任务与在其他线程执行是两件事：直接执行的 executor，或调用者执行的回退策略（如`CallerRunsPolicy`），仍可能在延迟调度线程上运行该任务。

如果 executor 拒绝该移交，这条拒绝路径会**为了保证活性而破坏延迟调度线程隔离保证**：返回的 stage 会在延迟调度线程中以拒绝异常完成，因此处理该异常完成的后续非 async action 也会在该线程执行。详见[超时移交（hand-over）：executor 拒绝](../internals/timeout-handover-rejection.md)。

更多说明参见：

- 演示问题的[`CfDelayDysfunctionDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/CfDelayDysfunctionDemo.java)
- `cffu backport`方法的`JavaDoc`： [`CFU#orTimeout()`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#orTimeout(F,long,java.util.concurrent.TimeUnit))
  / [`CFU#completeOnTimeout()`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#completeOnTimeout(F,T,long,java.util.concurrent.TimeUnit))
- 文章[`CompletableFuture`超时功能使用不当直接生产事故](https://juejin.cn/post/7411686792342274089)

## 支持超时的 `join`

`cf.join()`方法「没有超时会永远等待」，在业务中很危险❗️当意外出现长时间等待时，会导致：

- 主业务逻辑阻塞，没有机会做相应的处理，以及时响应用户
- 会费掉一个线程，线程是很有限的资源（一般几百个），耗尽线程意味着服务瘫痪故障

`join(timeout, unit)`方法即支持超时的`join`方法；就像`cf.get(timeout, unit)`之于`cf.get()`。

## Java 8 的 Backport

`Java 9+`的`CompletableFuture`方法可通过 cffu 在`Java 8`使用。

其中重要的`backport`功能有：

- 超时控制：`orTimeout` / `completeOnTimeout`
- 延迟执行：`delayedExecutor`
- 工厂方法：`failedFuture` / `completedStage` / `failedStage`
- 处理操作：`completeAsync` / `exceptionallyAsync` / `exceptionallyCompose` / `copy`
- 非阻塞读：`resultNow` / `exceptionNow`
- Java 18 及更早版本的计算状态：`cffuState()`，或静态方法`CompletableFutureUtils.state(...)`。
  `Cffu.state()`需要 Java 19+，因为返回类型是`Future.State`。

## 其他操作

- 一定不会修改`CF`结果的`peek`处理方法
  - `whenComplete`方法可能会修改`CF`的结果，返回`CF`的结果与输入并不一定一致
- 支持禁止强制篡改，`CffuFactoryBuilder#forbidObtrudeMethods`方法
- 在类方法附加完善的代码质量注解，在编码时`IDE`能尽早提示出问题
  - 如`@NonNull`、`@Nullable`、`@CheckReturnValue`、`@Contract`
- 异步异常完成，`completeExceptionallyAsync`方法
- 非阻塞地获取成功结果，对于失败的或还在运行中的`CF`则返回指定的缺省值，`getSuccessNow`方法
- 解包装`CF`异常成业务异常，`unwrapCfException`方法

## 更多功能说明

可以参见：

- [`Java API`文档](https://foldright.io/api-docs/cffu2/)
- 实现源码，如
  - [`Cffu.java`](../../cffu-core/src/main/java/io/foldright/cffu2/Cffu.java)、[`MCffu.java`](../../cffu-core/src/main/java/io/foldright/cffu2/MCffu.java)、[`BaseCffu.java`](../../cffu-core/src/main/java/io/foldright/cffu2/BaseCffu.java)、[`CffuFactory.java`](../../cffu-core/src/main/java/io/foldright/cffu2/CffuFactory.java)
  - [`CompletableFutureUtils.java`](../../cffu-core/src/main/java/io/foldright/cffu2/CompletableFutureUtils.java)、[`CfIterableUtils.java`](../../cffu-core/src/main/java/io/foldright/cffu2/CfIterableUtils.java)、[`CfParallelUtils.java`](../../cffu-core/src/main/java/io/foldright/cffu2/CfParallelUtils.java)
