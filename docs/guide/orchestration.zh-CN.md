# 编排方法与最佳实践

[中文文档](../../README_CN.md) · [English](orchestration.md)

<!-- START doctoc generated TOC please keep comment here to allow auto update -->
<!-- DON'T EDIT THIS SECTION, INSTEAD RE-RUN doctoc TO UPDATE -->

- [根据输入选择编排方法](#%E6%A0%B9%E6%8D%AE%E8%BE%93%E5%85%A5%E9%80%89%E6%8B%A9%E7%BC%96%E6%8E%92%E6%96%B9%E6%B3%95)
- [已有 `CompletableFuture` 的异常报告](#%E5%B7%B2%E6%9C%89-completablefuture-%E7%9A%84%E5%BC%82%E5%B8%B8%E6%8A%A5%E5%91%8A)
- [完成、取消与异常报告](#%E5%AE%8C%E6%88%90%E5%8F%96%E6%B6%88%E4%B8%8E%E5%BC%82%E5%B8%B8%E6%8A%A5%E5%91%8A)
- [返回所有结果](#%E8%BF%94%E5%9B%9E%E6%89%80%E6%9C%89%E7%BB%93%E6%9E%9C)
- [快速失败：`AllFailFast`](#%E5%BF%AB%E9%80%9F%E5%A4%B1%E8%B4%A5allfailfast)
- [首个成功结果：`AnySuccess`](#%E9%A6%96%E4%B8%AA%E6%88%90%E5%8A%9F%E7%BB%93%E6%9E%9Canysuccess)
- [部分成功结果：`AllSuccess` 和 `MostSuccess`](#%E9%83%A8%E5%88%86%E6%88%90%E5%8A%9F%E7%BB%93%E6%9E%9Callsuccess-%E5%92%8C-mostsuccess)
- [直接运行多个 `Action`](#%E7%9B%B4%E6%8E%A5%E8%BF%90%E8%A1%8C%E5%A4%9A%E4%B8%AA-action)
- [异步并行处理集合数据](#%E5%BC%82%E6%AD%A5%E5%B9%B6%E8%A1%8C%E5%A4%84%E7%90%86%E9%9B%86%E5%90%88%E6%95%B0%E6%8D%AE)
- [`anyOf` 返回具体类型](#anyof-%E8%BF%94%E5%9B%9E%E5%85%B7%E4%BD%93%E7%B1%BB%E5%9E%8B)
- [`CompletionStage` 输入](#completionstage-%E8%BE%93%E5%85%A5)

<!-- END doctoc generated TOC please keep comment here to allow auto update -->

编排方法 指 **有多个输入**的方法，其中输入 指 **需要并发执行的逻辑**。

相比其它更简单的并发编程方式（包含[结构化并发](https://openjdk.org/jeps/525)），能对多个输入进行**灵活高效的编排**，是`CompletableFuture`的优势。

## 根据输入选择编排方法

- **多个 `Action`（MISD）**：个数固定时用 `CompletableFutureUtils` 的 `m*` 或 `thenM*`，个数不固定时用 `CfIterableUtils` 的集合版本，返回类型不同时用 `CfTupleUtils`。
- **多个数据（SIMD）**：用 `CfParallelUtils` 的 `par*` 或 `thenPar*` 对集合中的数据执行相同的 `Action`。
- **已有的多个 `CompletionStage`**：使用 `*Of` 方法，变参用 `CompletableFutureUtils`，集合用 `CfIterableUtils`，异质结果用 `CfTupleUtils`。

处理多个数据时，应该优先使用集合。已有的对象数组可以用 [`Arrays.asList(...)`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/Arrays.html#asList(T...)) 转成集合。`par*` 和 `thenPar*` 不提供变参版本。

编排方法的完整分类（包括不存在的组合及其原因）参见 [api-method-classification.md](../design/api-method-classification.md)（英文）。

## 已有 `CompletableFuture` 的异常报告

相比上面的方法分组（多`Action`/多数据），这些输入多个`CompletableFuture`的方法：

- **会吞异常**❗️
  - 当输入`CompletableFuture`的运行抛出多个异常时，这些异常至多只能有一个能通过返回`CF`反馈给业务，其它的异常则被默默地吞掉，影响业务问题的排查
- 额外的包装逻辑代码繁琐，并且模糊了业务流程

> 在业务开发中，可以将这些输入多个`CompletableFuture`的方法当作下层基础方法，仅在必要时才使用。
>
> 在关键业务逻辑中，使用这些方法注意实现好异常报告逻辑（尤其是不要吞异常）：
> - 如何实现可以参考`cffu`实现代码，如`CompletableFutureUtils.mSupplyFailFastAsync()`
> - `cffu`库提供了实现编排异常报告的支持工具类[`SwallowedExceptionHandleUtils`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/eh/SwallowedExceptionHandleUtils.html)

## 完成、取消与异常报告

返回的 `CF` 完成，并不表示其它输入任务已经停止。
[`allResultsFailFastOf`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#allResultsFailFastOf(java.util.concurrent.CompletionStage...))
在一个输入失败时完成返回的 `CF`，
[`anySuccessOf`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#anySuccessOf(java.util.concurrent.CompletionStage...))
在一个输入成功时完成返回的 `CF`。其余输入会继续运行。
[`mostSuccessResultsOf`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#mostSuccessResultsOf(java.lang.Object,long,java.util.concurrent.TimeUnit,java.util.concurrent.CompletionStage...))
可以在超时时完成返回的 `CF`，尚未完成的输入会继续运行。
参见 [`AllFastFailDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/AllFastFailDemo.java)。

取消返回的 `CF` 不会取消输入 `CF`。
[`Cffu.cancel`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/Cffu.html#cancel(boolean))
用 `CancellationException` 完成该 `CF`。编排方法根据输入构造新的返回 `CF`，不会对输入调用 `cancel`。
JDK 的 `allOf` / `anyOf` 也是如此。
实现见 [`allFailFastOf0`](../../cffu-core/src/main/java/io/foldright/cffu2/CompletableFutureUtils.java)
和 [`anySuccessOf0`](../../cffu-core/src/main/java/io/foldright/cffu2/CompletableFutureUtils.java)。

返回的 `CF` 未携带的异常由谁报告：

- `*Of` 方法接收已有的 `CF`。返回的 `CF` 至多携带一个异常。
  其它输入异常仍留在输入 `CF` 上，库不会报告它们。
  需要检查这些 `CF`，或使用 [`SwallowedExceptionHandleUtils`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/eh/SwallowedExceptionHandleUtils.html)。
- `m*`、`thenM*`、`par*` 和 `thenPar*` 方法会创建输入任务。默认通过
  `SwallowedExceptionHandleUtils` 以 WARN 日志报告返回的 `CF` 未携带的异常。
  参见 [直接运行多个 `Action`](#%E7%9B%B4%E6%8E%A5%E8%BF%90%E8%A1%8C%E5%A4%9A%E4%B8%AA-action)。

## 返回所有结果

`CompletableFuture`的`allOf`方法的返回类型是`CF<Void>`，没有包含输入`CF`的结果。为了获取输入`CF`的运行结果，需要：

- 在`allOf`方法之后再通过入参`CF`的读操作（如`join` / `get`）来获取结果
  - 操作繁琐 🔧🤯
  - 在输入尚未完成时调用 `join` / `get` 会阻塞，增加死锁风险❗️\
    更多说明可以看看[CompletableFuture原理与实践 - 4.2.2 线程池循环引用会导致死锁](https://juejin.cn/post/7098727514725416967#heading-24)
- 或是在传入的`CompletableFuture Action`中设置外部的变量
  - 需要注意多线程读写的线程安全问题 ⚠️🔀\
    多线程读写涉及多线程数据传递的复杂性，遗漏并发逻辑的数据读写的正确处理是业务代码中的常见问题❗️
  - 并发深坑勿入，并发逻辑复杂易出Bug 🐞\
    如果涉及超时则会更复杂，`JDK CompletableFuture`自身在`Java 21`中也有这方面的[Bug修复](https://github.com/foldright/cffu/releases/tag/v1.0.0-Alpha20) ⏰

`cffu`的`allResultsFailFastOf` / `mSupplyFailFastAsync` / `thenMApplyMostSuccessAsync`等方法提供了返回输入`CF`结果的功能。使用这些方法获取输入`CF`的整体运行结果：

- 方便直接
- 因为返回的是有整体结果的`CF`，可以继续串接非阻塞的操作，所以自然减少了阻塞读方法（如`join` / `get`）的使用，尽量降低业务逻辑的死锁风险
- 规避了在业务逻辑中直接实现多线程读写逻辑的复杂线程安全问题与逻辑错误
- 使用「可靠实现与测试的」库所提供的并发功能而不是去直接实现 是 最佳实践 🏆✅

示例代码如下：

```java
CompletableFuture<Integer> cf1 = CompletableFuture.completedFuture(21);
CompletableFuture<Integer> cf2 = CompletableFuture.completedFuture(42);
CompletableFuture<List<Integer>> results = CompletableFutureUtils.allResultsOf(cf1, cf2);
System.out.println(results.join()); // [21, 42]
```

> 完整可运行的Demo代码参见[`AllResultsOfDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/AllResultsOfDemo.java)。

## 快速失败：`AllFailFast`

`CompletableFuture`的`allOf`方法会等待所有输入`CF`运行完成；即使有`CF`失败了也要等待后续`CF`都运行完成，再返回一个失败的`CF`。

对于业务逻辑来说，这样失败且继续等待的策略（`AllComplete`），降低了业务响应性。

业务需要的是，当有输入`CF`失败了则快速失败不再做于事无补的等待（`AllFailFast`）。

- `cffu`提供了相应的`allResultsFailFastOf`等方法，支持`AllFailFast`并发执行策略
- `AllFailFast`并发执行策略是异步任务编排中最有用常用的模式
- `AllFailFast` / `AllComplete`两者都是，仅当**所有的**输入都成功时，才返回**成功的**结果

更多说明可以看看文章[`CompletableFuture`如何实现异步任务编排中最常用的模式 —— 快速失败](https://juejin.cn/post/7420597224546091059)。

示例代码如下：

```java
CompletableFuture<Integer> pending = new CompletableFuture<>();
CompletableFuture<Integer> failed = CompletableFutureUtils.failedFuture(new RuntimeException());
System.out.println(CompletableFutureUtils.allResultsFailFastOf(pending, failed).isDone()); // true
System.out.println(CompletableFutureUtils.allResultsOf(pending, failed).isDone()); // false
```

> 完整可运行的Demo代码参见[`AllFastFailDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/AllFastFailDemo.java)。

## 首个成功结果：`AnySuccess`

`CompletableFuture`的`anyOf`方法返回首个完成的`CF`，不会等待后续没有完成的`CF`；即使首个完成的`CF`是失败的，也会返回这个失败的`CF`结果。

业务逻辑一般需要的是首个成功的`CF`结果（`AnySuccess`），而不是首个完成但失败的`CF`（`AnyComplete`）。

- `AnySuccess`是异步任务编排中最有用常用的模式
- `cffu`提供了相应的`anySuccessOf`等方法，支持`AnySuccess`并发执行策略
- `anySuccessOf`只有当所有的输入`CF`都失败时，才返回失败结果

示例代码如下：

```java
CompletableFuture<Integer> failed = CompletableFutureUtils.failedFuture(new RuntimeException());
CompletableFuture<Integer> success = CompletableFuture.completedFuture(42);
System.out.println(CompletableFutureUtils.anySuccessOf(failed, success).join()); // 42
```

> 完整可运行的Demo代码参见[`AnySuccessDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/AnySuccessDemo.java)。

## 部分成功结果：`AllSuccess` 和 `MostSuccess`

- 返回多个`CF`中成功的结果，对于失败的`CF`返回指定的缺省值
  - 业务逻辑包含容错时，当某些`CF`处理出错时可以使用成功的那部分结果，而不是整体失败
  - `cffu`提供了相应的`allSuccessResultsOf`等方法，支持`AllSuccess`并发执行策略
- 返回指定时间内多个`CF`中成功的结果，对于失败或超时的`CF`返回指定的缺省值
  - 业务是最终一致性时，尽量返回有的结果；对于没能及时返回还在运行中的`CF`，结果会写到分布式缓存中下次业务请求就有了，以避免重复计算
  - 这是个常见业务使用模式，`cffu`提供了相应的`mostSuccessResultsOf`等方法，支持`MostSuccess`并发执行策略

> 📔 关于多个`CF`的并发执行策略，可以看看`JavaScript`规范[`Promise Concurrency`](https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Promise#promise_concurrency)；在`JavaScript`中，`Promise`即对应`CompletableFuture`。
>
> `JavaScript Promise`提供了4个并发执行方法：
>
> - [`Promise.all()`](https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Promise/all)：等待所有`Promise`运行成功，只要有一个失败就立即返回失败（`AllFailFast`）
> - [`Promise.allSettled()`](https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Promise/allSettled)：等待所有`Promise`运行完成，不管成功失败（`AllComplete`）
> - [`Promise.any()`](https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Promise/any)：赛马模式，立即返回首个成功的`Promise`（`AnySuccess`）
> - [`Promise.race()`](https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Promise/race)：赛马模式，立即返回首个完成的`Promise`（`AnyComplete`）
>
> PS：`JavaScript Promise`的方法命名考究～ 👍
>
> `cffu`的新方法支持了`JavaScript Promise`规范的并发执行方式～

示例代码如下：

```java
CompletableFuture<Integer> success = CompletableFuture.completedFuture(42);
CompletableFuture<Integer> slow = new CompletableFuture<>();
CompletableFuture<Integer> failed = CompletableFutureUtils.failedFuture(new RuntimeException());

System.out.println(CompletableFutureUtils.mostSuccessResultsOf(
        -1, 100, TimeUnit.MILLISECONDS, success, slow, failed).join()); // [42, -1, -1]
slow.complete(4242);
System.out.println(CompletableFutureUtils.allSuccessResultsOf(
        -1, success, slow, failed).join()); // [42, 4242, -1]
```

> 完整可运行的Demo代码参见[`ConcurrencyStrategyDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/ConcurrencyStrategyDemo.java)。

## 直接运行多个 `Action`

直接提交多个 `Action`，无需先把每个 `Action` 包装成 `CompletableFuture`。
当多个 `Action` 失败时，`cffu` 默认通过日志报告返回的 `CF` 未能传递的异常。
手动包装时需要[自行处理这些异常](#已有-completablefuture-的异常报告)。

这些多`Action`的方法也配套实现了「不同的并发执行策略」与「返回多个输入`CF`结果」的支持。

示例代码如下：

```java
CompletableFutureUtils.mRunAsync(
    () -> System.out.println("task1"),
    () -> System.out.println("task2"),
    () -> System.out.println("task3")
).join();
cffuFactory.completedFuture("task").thenMAcceptAsync(
    (String v) -> System.out.println(v + "1"),
    v -> System.out.println(v + "2"),
    v -> System.out.println(v + "3")
).join();
```

> 完整可运行的Demo代码参见[`MultipleActionsDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/MultipleActionsDemo.java)。

## 异步并行处理集合数据

对于多个数据进行异步并行处理是业务常见需求，但使用`CompletableFuture`实现会比较繁琐复杂；
也模糊了业务流程，且简单实现**可能吞异常**❗
返回的 `CF` 至多携带一个异常；其它失败若实现未报告，可能无人报告。

`cffu`提供了异步并行处理的方法，解决上述问题。

这些异步并行处理的方法也配套实现了「不同的并发执行策略」的支持。

示例代码如下：

```java
CfParallelUtils.parApplyFailFastAsync(
    Arrays.asList(42, 43, 44),
    x -> x + 1
).thenAccept(System.out::println).join();
// output: [43, 44, 45]
```

> 完整可运行的Demo代码参见[`CfParallelDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/CfParallelDemo.java)。

## `anyOf` 返回具体类型

`CompletableFuture`的`anyOf()`方法返回类型是`Object`，丢失具体类型，使用返回值时需要转型操作不方便，也不类型安全。

`cffu`提供的`anySuccessOf()` / `anyOf()`方法，返回具体类型`T`，而不是返回`Object`。

## `CompletionStage` 输入

`CompletableFuture`的`allOf()` / `anyOf()`方法输入参数类型是`CompletableFuture`，而不是更宽泛的`CompletionStage`类型；对于`CompletionStage`类型的输入，则需要调用`CompletionStage#toCompletableFuture`方法做转换。

`cffu`提供的`allOf()` / `anyOf()`方法输入更宽泛的`CompletionStage`参数类型，使用更方便。
