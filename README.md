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

📖 English Documentation | 📖 [中文文档](README_CN.md)

--------------------------------------------------------------------------------

👉 Java CompletableFuture-Fu ("CF-Fu", pronounced "Shifu" 🦝) is a tiny library that improves
the [`CompletableFuture(CF)`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CompletableFuture.html)
usage experience and reduces misuse, enabling more convenient, efficient, and safe use of `CF` in your application. 😋🚀🦺

## Quick start

```xml
<dependency>
  <groupId>io.foldright</groupId>
  <artifactId>cffu2</artifactId>
  <version>2.0.7</version>
</dependency>
```

[Gradle · BOM · TTL](docs/guide/dependencies.md)

Run two tasks in parallel. If either fails, the result fails without waiting for the other task.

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

> Complete runnable source:
> [`QuickStart.java`](cffu-core/src/test/java/io/foldright/demo/QuickStart.java).

## 🔧 Features

- Collect results in input order with `allResultsOf`, or fail early with `allResultsFailFastOf`.
- Take the first successful result with `anySuccessOf`, or keep partial results with `allSuccessResultsOf` and `mostSuccessResultsOf`.
- Run multiple actions directly with `mSupplyAsync` or process a collection in parallel with `parApplyFailFastAsync`.
- Set the default executor once per `CffuFactory`, handle specific exceptions with `catching`, and bound waits with `join(timeout, unit)`.
- Use newer `CompletableFuture` methods on Java 8, including `failedFuture`, `orTimeout` and `resultNow`.

## 📚 Documentation

- [Usage modes](docs/guide/getting-started.md) · [Migration from `CompletableFuture`](docs/guide/migration.md)
- [Orchestration and best practices](docs/guide/orchestration.md) · [Other features](docs/guide/features.md)
- [Java API](https://foldright.io/api-docs/cffu2/) · [Examples](demos/cffu-demo/src/main/java/io/foldright/demo/cffu2)
- [About `CompletableFuture`](docs/completable-future/about.md) · [CompletableFuture Guide (中文)](docs/completable-future/README.md)
- [All documentation](docs/README.md)
- [`CF/cffu` Juejin Column](https://juejin.cn/column/7413672189316038719) by `cffu` developer [`@linzee1`](https://github.com/linzee1)

## Contributing

- For suggestions and questions, [submit an Issue](https://github.com/foldright/cffu/issues/new)
- To contribute, [fork the project](https://github.com/foldright/cffu/fork) and open a pull request.

- [Build and test](docs/development/build-and-test.md) · [Apache License 2.0](LICENSE)

## 👋 About the Library Name

`cffu` is short for `CompletableFuture-Fu`; pronounced as `C Fu`, which sounds like `Shifu`.

Yes, it may remind you of the cute raccoon shifu from "Kung Fu Panda"~ 🦝

<img src="https://user-images.githubusercontent.com/1063891/230850403-87ff74de-1acb-4aff-b9b4-632e4e51e225.png" width="40%" alt="shifu" />
