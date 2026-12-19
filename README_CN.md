# <div align="center"><img src="https://github.com/foldright/cffu/assets/1063891/124658cd-025f-471e-8da1-7eea0e482915" alt="🦝 CompletableFuture-Fu(CF-Fu)"></div>

<p align="center">
<a href="https://github.com/foldright/cffu/actions/workflows/fast_ci.yaml"><img src="https://img.shields.io/github/actions/workflow/status/foldright/cffu/fast_ci.yaml?branch=2.x-dev&logo=github&logoColor=white&label=fast%20ci" alt="Fast Build CI"></a>
<a href="https://github.com/foldright/cffu/actions/workflows/ci.yaml"><img src="https://img.shields.io/github/actions/workflow/status/foldright/cffu/ci.yaml?branch=2.x-dev&logo=github&logoColor=white&label=strong%20ci" alt="Strong Build CI"></a>
<a href="https://app.codecov.io/gh/foldright/cffu/tree/2.x-dev"><img src="https://img.shields.io/codecov/c/github/foldright/cffu/2.x-dev?logo=codecov&logoColor=white" alt="Codecov"></a>
<a href="https://qodana.cloud/projects/A61Yy/reports?branch=2.x-dev"><img src="https://img.shields.io/github/actions/workflow/status/foldright/cffu/qodana_code_quality.yml?branch=2.x-dev&logo=jetbrains&logoColor=white&label=qodana" alt="Qodana Code Inspections"></a>
<a href="https://openjdk.java.net/"><img src="https://img.shields.io/badge/Java-8+-339933?logo=openjdk&logoColor=white" alt="Java support"></a>
<a href="https://www.apache.org/licenses/LICENSE-2.0.html"><img src="https://img.shields.io/github/license/foldright/cffu?color=4D7A97&logo=apache" alt="License"></a>
<a href="https://foldright.io/api-docs/cffu2/"><img src="https://img.shields.io/github/release/foldright/cffu?label=javadoc&color=339933&logo=read-the-docs&logoColor=white&filter=v2.*" alt="Javadocs"></a>
<a href="https://central.sonatype.com/artifact/io.foldright/cffu2/versions"><img src="https://img.shields.io/maven-central/v/io.foldright/cffu2?logo=apache-maven&logoColor=white" alt="Maven Central"></a>
<a href="https://github.com/foldright/cffu/releases"><img src="https://img.shields.io/github/release/foldright/cffu.svg?filter=v2.*" alt="GitHub Releases"></a>
<a href="https://github.com/foldright/cffu/stargazers"><img src="https://img.shields.io/github/stars/foldright/cffu?style=flat" alt="GitHub Stars"></a>
<a href="https://github.com/foldright/cffu/fork"><img src="https://img.shields.io/github/forks/foldright/cffu?style=flat" alt="GitHub Forks"></a>
<a href="https://github.com/foldright/cffu/issues"><img src="https://img.shields.io/github/issues/foldright/cffu" alt="GitHub Issues"></a>
<a href="https://github.com/foldright/cffu/graphs/contributors"><img src="https://img.shields.io/github/contributors/foldright/cffu" alt="GitHub Contributors"></a>
<a href="https://github.com/foldright/cffu"><img src="https://img.shields.io/github/repo-size/foldright/cffu" alt="GitHub repo size"></a>
<a href="https://gitpod.io/#https://github.com/foldright/cffu"><img src="https://img.shields.io/badge/Gitpod-ready to code-339933?label=gitpod&logo=gitpod&logoColor=white" alt="gitpod: Ready to Code"></a>
</p>

[📖 English Documentation](README.md) | 📖 中文文档

--------------------------------------------------------------------------------

👉 `cffu`（`CompletableFuture-Fu` 🦝）是一个小小的[`CompletableFuture(CF)`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CompletableFuture.html)辅助增强库，提升`CF`使用体验并减少误用，在业务中更方便高效安全地使用`CF`。😋🚀🦺

## 快速开始

```xml
<dependency>
  <groupId>io.foldright</groupId>
  <artifactId>cffu2</artifactId>
  <version>2.0.7</version>
</dependency>
```

[Gradle · BOM · TTL](docs/guide/dependencies.md)

并行执行两个任务。任一任务失败就快速返回失败，不必等待另一个任务完成。

```java
import io.foldright.cffu2.CffuFactory;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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
```

> 完整可运行源码参见
> [`QuickStart.java`](cffu-core/src/test/java/io/foldright/demo/QuickStart.java)。

## 🔧 功能

- `allResultsOf` 按输入顺序返回多个结果，`allResultsFailFastOf` 支持快速失败。
- `anySuccessOf` 返回首个成功的结果，`allSuccessResultsOf` 和 `mostSuccessResultsOf` 支持保留部分成功结果。
- `mSupplyAsync` 直接运行多个 `Action`，`parApplyFailFastAsync` 异步并行处理集合数据。
- 通过 `CffuFactory` 设置缺省业务线程池，用 `catching` 处理指定异常类型，用 `join(timeout, unit)` 限制等待时间。
- 在 Java 8 使用高版本的 `CompletableFuture` 方法，如 `failedFuture`、`orTimeout` 和 `resultNow`。

## 📚 文档

- [两种使用方式](docs/guide/getting-started.zh-CN.md) · [从 `CompletableFuture` 迁移](docs/guide/migration.zh-CN.md)
- [编排方法与最佳实践](docs/guide/orchestration.zh-CN.md) · [其他功能](docs/guide/features.zh-CN.md)
- [Java API](https://foldright.io/api-docs/cffu2/) · [示例代码](demos/cffu-demo/src/main/java/io/foldright/demo/cffu2)
- [`CompletableFuture` Guide](docs/completable-future/README.md)
- [文档索引](docs/README.md)
- `cffu`开发者[`@linzee1`](https://github.com/linzee1)的[`CF/cffu`掘金专栏](https://juejin.cn/column/7413672189316038719)

## 参与贡献

- 建议和提问，[提交 Issue](https://github.com/foldright/cffu/issues/new)
- [Fork 项目](https://github.com/foldright/cffu/fork) 后通过 Pull Request 贡献代码。
- [构建与测试](docs/development/build-and-test.md) · [Apache License 2.0](LICENSE)

## 👋 关于库名

`cffu` 是 `CompletableFuture-Fu`的缩写；读作`C Fu`，谐音`Shifu/师傅`。

嗯嗯，想到了《功夫熊猫》里可爱的小浣熊师傅吧～ 🦝

<img src="https://user-images.githubusercontent.com/1063891/230850403-87ff74de-1acb-4aff-b9b4-632e4e51e225.png" width="40%" alt="shifu" />
