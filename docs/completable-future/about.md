# About `CompletableFuture`

Managing concurrent execution is a complex and error-prone problem,
and the industry has a large number of tools and frameworks available.

> For a broad understanding of concurrency tools and frameworks, you can check out books like
> "[Seven Concurrency Models in Seven Weeks](https://www.google.com/books/edition/Seven_Concurrency_Models_in_Seven_Weeks/TspYEQAAQBAJ)",
> "[Programming Concurrency on the JVM](https://www.google.com/books/edition/Programming_Concurrency_on_the_JVM/xstYEQAAQBAJ)",
> "[Learning Concurrent Programming in Scala (Second Edition)](https://www.google.com/books/edition/Learning_Concurrent_Programming_in_Scala/D1QoDwAAQBAJ)".

Among them, [`CompletableFuture(CF)`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CompletableFuture.html)
has its advantages:

- **Widely Known and Widely Used**
  - `CompletableFuture` was provided in `Java 8` released in 2014
  - The parent interface [`Future`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/Future.html)
    of `CompletableFuture` was provided as early as `Java 5` released in 2004. Although the `Future`
    interface doesn't support asynchronous retrieval of execution results and orchestration of concurrent execution logic,
    it has made the majority of `Java` developers familiar with the typical concept and tool of `Future`
- **Powerful but Not Excessively Complex**
  - Sufficient to handle daily business asynchronous concurrency needs
  - Other large-scale concurrency frameworks (such as [`Akka`](https://akka.io/), [`RxJava`](https://github.com/ReactiveX/RxJava))
    require much more understanding to use. Of course, basic concurrency concerns and their complexity
    are independent of which specific tool is used and must all be understood and paid attention to
- **High-Level Abstraction**
  - Or expressing technical concurrent processes in the form of business processes
  - Can avoid or reduce the use of cumbersome and error-prone basic concurrent coordination tools:
    [Synchronizers](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/package-summary.html#synchronizers-heading)
    (such as [`CountDownLatch`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CountDownLatch.html),
    [`CyclicBarrier`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CyclicBarrier.html),
    [`Phaser`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/Phaser.html)),
    [Locks](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/locks/package-summary.html),
    and [atomic classes](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/atomic/package-summary.html)
- **Built into `Java` Standard Library**
  - No additional dependencies required, almost always available
  - Believed to have extremely high implementation quality

Like other concurrency tools and frameworks, `CompletableFuture` is used for:

- Concurrent execution of business logic, or orchestrating concurrent processing flows or asynchronous tasks
- Multicore parallel processing, making full use of resources
- Shortening request response time and improving business responsiveness

It's worth understanding and applying in more depth. 💕

[CompletableFuture Guide (中文)](README.md)
