# 🦝 `Cffu` executor wrapper provider SPI implementation for TTL

<p align="center">
<a href="https://openjdk.java.net/"><img src="https://img.shields.io/badge/Java-8+-339933?logo=openjdk&logoColor=white" alt="Java support"></a>
<a href="https://central.sonatype.com/artifact/io.foldright/cffu2-ttl-executor-wrapper/versions"><img src="https://img.shields.io/maven-central/v/io.foldright/cffu2-ttl-executor-wrapper?logo=apache-maven&logoColor=white" alt="Maven Central"></a>
<a href="https://foldright.io/api-docs/cffu2/"><img src="https://img.shields.io/maven-central/v/io.foldright/cffu2-ttl-executor-wrapper?label=javadoc&logo=read-the-docs&logoColor=white" alt="Javadocs"></a>
</p>

`Cffu` executor wrapper provider(`ExecutorWrapperProvider`) SPI implementation for
[📌TransmittableThreadLocal(TTL)](https://github.com/alibaba/transmittable-thread-local).

Integrate [`TransmittableThreadLocal`](https://github.com/alibaba/transmittable-thread-local),
auto wrap cffu executor by `TtlExecutors.getTtlExecutor(...)`.

## When wrapping applies

This module is a runtime SPI. [`CffuFactoryBuilder`](../cffu-core/src/main/java/io/foldright/cffu2/CffuFactoryBuilder.java)
loads `ExecutorWrapperProvider` implementations with `ServiceLoader` when the class initializes.

Wrapping applies when a [`CffuFactory`](../cffu-core/src/main/java/io/foldright/cffu2/CffuFactory.java) is constructed
(`CffuFactory.builder(executor)`) and when a `Cffu` or `CffuFactory` method wraps an executor through
`cffuScreened` or `cffuUnscreened`. `CffuFactory.defaultExecutor()` still returns the original executor
passed to the builder; async work on that factory uses the wrapped executor.

Adding this runtime dependency does not wrap every static
[`CompletableFutureUtils`](../cffu-core/src/main/java/io/foldright/cffu2/CompletableFutureUtils.java) call.
Those methods use the executor they are given and do not go through the factory SPI.
See [architecture](../docs/development/architecture.md#spi-extension).

## 🍪 Dependency

This dependency should only be used at `Runtime`.

- For `Maven` projects:

  ```xml

  <dependency>
    <groupId>io.foldright</groupId>
    <artifactId>cffu2-ttl-executor-wrapper</artifactId>
    <scope>runtime</scope>
    <version>2.0.7</version>
  </dependency>
  ```
- For `Gradle` projects:

  Gradle Kotlin DSL
  ```groovy
  runtimeOnly("io.foldright:cffu2-ttl-executor-wrapper:2.0.7")
  ```
  Gradle Groovy DSL
  ```groovy
  runtimeOnly 'io.foldright:cffu2-ttl-executor-wrapper:2.0.7'
  ```

`cffu2-ttl-executor-wrapper` has published to maven central, find the latest version at
[central.sonatype.com](https://central.sonatype.com/artifact/io.foldright/cffu2-ttl-executor-wrapper/versions).
