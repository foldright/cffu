# Dependencies

> You can check the latest available version list at
> [central.sonatype.com](https://central.sonatype.com/artifact/io.foldright/cffu2/versions).

## `cffu2`

- For `Maven` projects:

  ```xml
  <dependency>
    <groupId>io.foldright</groupId>
    <artifactId>cffu2</artifactId>
    <version>2.0.7</version>
  </dependency>
  ```
- For `Gradle` projects:

  Gradle Kotlin DSL
  ```kotlin
  implementation("io.foldright:cffu2:2.0.7")
  ```
  Gradle Groovy DSL
  ```groovy
  implementation 'io.foldright:cffu2:2.0.7'
  ```

## `cffu2-bom`

- For `Maven` projects:

  ```xml
  <dependency>
    <groupId>io.foldright</groupId>
    <artifactId>cffu2-bom</artifactId>
    <version>2.0.7</version>
    <type>pom</type>
    <scope>import</scope>
  </dependency>
  ```
- For `Gradle` projects:

  Gradle Kotlin DSL
  ```kotlin
  implementation(platform("io.foldright:cffu2-bom:2.0.7"))
  ```
  Gradle Groovy DSL
  ```groovy
  implementation platform('io.foldright:cffu2-bom:2.0.7')
  ```

## `cffu2-ttl-executor-wrapper`

[TransmittableThreadLocal (TTL) integration and runtime dependency](../../cffu-ttl-executor-wrapper/README.md)
