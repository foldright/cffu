# Wording

Rules for Javadoc, comments, exception and log messages, and the READMEs.
Code identifiers stay as they are. Do not rename a method or field so that it matches these prose rules.

Read this before changing `must` / `should` / `may`, `i.e.` / `e.g.`, or a fixed term such as `minimal stage`.
The last section lists text that already has the right strength. Leave it.

The shape of a method's Javadoc — what the summary sentence says, what it defers to another method,
and what it must not document — is in [javadoc.md](javadoc.md).

Chinese README text uses the same distinctions: `即` = `i.e.`, `如` = `e.g.`, `尤其是` = `in particular`, `应该` = `should`, `必须` / `不得` = `must` / `must not`. `即使` is not `即`.

## Choose the strength first

Pick the word from the claim, not from emphasis.

| Word | Claim | Use it for | Do not use it for |
| --- | --- | --- | --- |
| `must` / `must not` | requirement or prohibition | a violated call is illegal: preconditions, invariants, type safety | advice that has a legal alternative |
| `should` / `should not` | recommendation | a legal alternative exists, or the next sentence states what happens if the advice is ignored | an `IllegalArgumentException` precondition |
| `may` | permission, or a possible outcome | `may be a minimal stage`, `may throw` | an outcome the contract guarantees |
| `can` | ability | the method is able to break something | an obligation |
| `will` | guaranteed outcome | a failed slot `will contain valueIfNotSuccess` | a merely possible outcome |

`if` is for something that might not happen (`if it does throw`). `when` is for an expected event (`when this stage completes`).
In a contract sentence, state a cause with `because`. `since` also means "after a point in time".
Put `only` next to the words it limits (`is only read explicitly`).

A `should` whose next sentence defines the failure behavior stays `should`.
`whenComplete` says the action should not throw, then states what the returned stage does if it throws.
Changing that to `must not` contradicts the following rules. It is also the JDK wording. Copy a JDK contract with the JDK's `should` or `must`.

## An invariant that has already failed

`should never happen` means "this was not expected".
`must never happen` is a prohibition spoken at the moment the prohibition has already failed.
Neither is the message to log.

State the invariant with `must not`. State the observation separately.

```text
// Invariant: workerCount must not exceed maxConcurrency.
... Invariant violated: workerCount must not exceed maxConcurrency.
Please report this issue to the cffu library!
```

A precondition that throws is the same strength. `defaultExecutor must not be a CffuDefaultExecutor` matches `IllegalArgumentException`. `should never be` reads as advice.

`in general` allows exceptions. `NEVER` does not. Do not write them in one sentence.

- Still a legal entry point: `Do not use this unless ...` or `Do not use this method; use X instead`. `LLCF` and `cffuUnwrap()` are this case.
- Using it is wrong: `must not`. `CffuFactoryBuilder.POISON_FACTORY` is this case: application code must not use it.

## Equivalence and examples

`i.e.` and `即` restate the same thing. The text after them is the definition, not a sample.
`e.g.` and `如` introduce examples. The list is not exhaustive.
`in particular` and `尤其是` name one part of a wider claim. They are not a restatement.

Use `i.e.` only when both sides are the same fact.

- Same fact: `locking[0]` is true if and only if `syncRun()` has not run. `i.e.` fits. `iff` is the stricter form of that same claim.
- Same fact: the default log format is `ExceptionLogFormat.FULL`.
- Same fact: `M*` methods are the Multi-Actions methods. That is a name expanded, not an example.
- Not the same fact: `CallerRunsPolicy` is one executor that runs on the caller thread. `DirectExecutor` is another. Write `e.g. CallerRunsPolicy or a direct executor`, not `i.e. CallerRunsPolicy`.
- Not the same fact: "good exception reporting" is wider than "do not swallow exceptions". Write `in particular, do not swallow exceptions`.
- Not the same fact: a collection is one kind of `Iterable`. `MCffu` says `an Iterable of elements, e.g. a collection`.

`including` names members of a set. The list may be incomplete, so do not add `etc.` or `等` after `including`, `such as`, `e.g.`, or `如`.
`subclass` means `extends`. An implementation of an interface is not a subclass. `CompletionStage, including Cffu and CompletableFuture` is the membership claim. Keep `subclass` for a class that extends another class, such as a customized subclass of `CompletableFuture`.

A causal or `i.e.` clause has to be true of that method. Do not copy the neighboring method's reason.
`f_toCf0` may return a minimal stage because it reuses the input instance.
`f_toCfCopy0` may return a minimal stage because a minimal stage input is returned as-is: a copy of a minimal stage is still a minimal stage.

When `may` and `must not` share a sentence, say what the `must not` attaches to.

```text
the returned cf may be a minimal stage, and then it must not be written or explicitly read
(e.g. complete, get, join). Otherwise, those calls may throw UnsupportedOperationException.
```

`complete` is a write. An example of "written or read" needs a read as well.

One proper name is not the whole category.

- `*Async` methods that do not take an `Executor` use `ForkJoinPool.commonPool()`. An overload that takes an `Executor` does not.
- An async method whose executor runs on the caller thread still runs on the completing thread. "Guaranteed to execute asynchronously" is not the same statement as "created with an async method". The timeout caution uses `e.g.` and names that executor limit.

For new text, write `or` when either condition is enough and `and` when both are required. Do not write `and/or` in new text.
The existing timeout CAUTION already uses `and/or` between two sufficient conditions. Leave those four bullets. The wording fix there was `i.e.` to `e.g.`, and it is done.

In Javadoc and comments, prefer `e.g.` to `for example`. `ExecutionHelpers` uses `e.g. timeouts`.

## Fixed terms

In prose, write `minimal stage` and `non-minimal stage`. Do not write `minimal-stage` or `non-minimal-stage`.
That is the JDK term. A hyphen is a second name for the same concept.

This applies to Javadoc, comments, and README text. It does not apply to identifiers. Leave `isMinimalStage`, `checkMinimalStage`, `minimalCompletionStage`, and the same camel-case names.

When a term already has one spelling in this library, use that spelling in new prose. Do not introduce a synonym.

`async` is the modifier, `asynchronously` is the adverb: `an async method`, `an async task`,
but `runs the action asynchronously`. Do not use `async` as an adverb.

## Javadoc tag texts and links

Method type parameters (`@param <X>`) are documented on public user API methods only.
Do not add them to `private` or package-private methods: non-public methods do not
appear in the published Javadoc and do not need them.

Visibility decides, not naming. `LLCF` methods are public user API for library
writers — the `f_` prefix and `0` suffix are a deliberate naming convention,
explained in the `LLCF` class Javadoc — and document type parameters like other
public methods. `BaseCffu` public methods are user API too (users call them
through `Cffu` and `MCffu`). Methods of the `internal` package are not public API.

Public API methods that do not document type parameters:

- Methods with reference-style Javadoc (`X variant of Y` / `Shortcut to method Y`)
  defer the parameter documentation to the referenced method and carry no `@param`
  tags at all, type parameters included. See the note on compound methods in
  [javadoc.md](javadoc.md#what-a-compound-method-must-not-document).
- Simple methods whose type parameters are self-evident: the `Tuple2`..`Tuple5`
  `of` factories and the `nonExSwallowed*` function wrappers.

Tag descriptions start lower case, and the style is the same throughout the library:
`@param <T> the type of the value`, not `The type of the value`.
Regular `@param` tags come first, then type parameters `@param <X>`, in declaration order.

Type-parameter descriptions name the role of the parameter:

| Role | Wording |
| --- | --- |
| result of the given stage parameter | `the result type of the given stage` |
| results of given stage parameters | `the result type of the given stages` |
| result of a `CompletableFuture` / `Future` parameter | `the result type of the given CompletableFuture` / `the result type of the given future` |
| result of the other stage | `the type of the other CompletionStage's result` |
| value type of a future result or a value parameter | `the type of the value` |
| return of a function-shaped input (`Function`, `Supplier`) | `the function's return type` |
| receiver stage type | `the type of the given stage` |
| returned stage type | `the type of the returned stage` |
| result of the returned Cffu | `the type of the returned Cffu's result` |
| result collection / element type of the returned MCffu-family future | `the result collection type of the returned future` / `the data element type of result collection` |
| result of this future's `join` (class level) | `the result type returned by this future's {@code join}` / `the result collection type returned by this future's {@code join}` |
| caught exception | `the type of the exception to catch` |

When a type parameter fits more than one row, the given-stage result and value
wordings take priority over `the function's return type`: `catching` documents
`<T>` as `the result type of the given stage`, and `completeAsync` documents
`<T>` as `the type of the value`, even though in both a function returns `? extends T`.

`the function's return type` covers `Supplier` inputs as well as `Function` ones: the parameter text
calls the supplier "a function returning the value", the wording matches the JDK
(`CompletableFuture#supplyAsync`), and one spelling keeps the library consistent.
Do not split it into a `Supplier` variant.

A `*AndForget` method that returns `void` states it in a concise parenthetical whose subject is the
method: `and forgets (returns {@code void})`. The verbs are third person singular.
Do not write `(the action's result is {@code void})` or `(return {@code void})`.

A `*AndForget` method that returns the caller's stage **must not** write that parenthetical.
The method does not return `void`, and the claim contradicts its own `@return`.
State what the action's result and completion event do instead, as
[javadoc.md](javadoc.md#andforget) describes.

A Javadoc link to a method carries an explicit short label: `{@link #foo foo}`.
The label is not redundant: without it, the generated link text is the full method signature.

## Leave these alone

Changing these makes the contract less accurate, or it edits a quotation.

| Text | Why it stays |
| --- | --- |
| `Errors should never pass silently. Unless explicitly silenced.` | Quotation from Python PEP 20. |
| `whenComplete`: the supplied action `should not throw` | The next sentences define the result if it throws. `must not` would contradict them. This matches the JDK. |
| `@CheckReturnValue`: `should use the returned ...; otherwise, use ...` | There is a named alternative, so `should` is the right strength. Which methods get the annotation, and the other `explanation` shapes, are in [check-return-value.md](check-return-value.md). |
| README advice: handle specific exceptions, prefer collections to arrays, treat multi-`CompletableFuture` methods as lower-level | Recommendations, not prohibitions. |
| `locking[0]` is true `iff` the caller still holds the lock (`i.e.` `syncRun()` has not run) | The two sides are the same condition. |
| Default log format `i.e. ExceptionLogFormat.FULL` | The `i.e.` names that enum constant. |
| `M*` methods, `i.e.` Multi-Actions methods, and the same name expansions | The `i.e.` expands the name. |
| `e.g., Java 25+ uses ForkJoinPool.asyncCommonPool()` | Java 25 is one example of matching JDK behavior. |
| Timeout CAUTION bullets that already say `and/or` | Each bullet is sufficient. Do not edit them only to replace `and/or`. |
| Test log text such as `this task should never run` | Test narrative, not a library contract. |
