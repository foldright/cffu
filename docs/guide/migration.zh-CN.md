# 从 `CompletableFuture` 迁移到 `Cffu`

[中文文档](../../README_CN.md) · [English](migration.md)

为了方便自然地使用`cffu`库的增强功能与方法，可以迁移使用`CompletableFuture`类的已有代码到`Cffu`类。

## 如果可以修改使用`CompletableFuture`的代码

迁移到`Cffu`类，包含2步简单的修改：

- 在类型声明地方，将`CompletableFuture`类改成`Cffu`类
- 在`CompletableFuture`静态方法调用的地方，将类名`CompletableFuture`改成`cffuFactory`实例

> 之所以可以这样迁移，是因为：
>
> - `CompletableFuture`类的所有实例方法都在`Cffu`类中有实现，且有相同的方法签名与功能
> - `CompletableFuture`类的所有静态方法都在`CffuFactory`类中有实现，且有相同的方法签名与功能

## 如果不能修改使用`CompletableFuture`的代码（如在外部库中返回的`CF`）

使用[`CffuFactory.toCffu(CompletionStage)`方法](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CffuFactory.html#toCffu(java.util.concurrent.CompletionStage))，将`CompletableFuture`或`CompletionStage`转换成`Cffu`类型。
