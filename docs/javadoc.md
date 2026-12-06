# Method Javadoc

How to write the Javadoc of a public method: what the summary sentence says, what a method defers to
another method instead of restating, and what it **must not** document.
`must` / `must not` below are requirements.
`should` is a recommendation: a legal alternative exists.
See [wording.md](wording.md) for those strengths and for the choice of words.

Read this before rewriting a method's Javadoc.
The classification of the orchestration methods is in
[api-method-classification.md](api-method-classification.md).
The `*AndForget` design decisions and their cost are in [api-design.md](api-design.md).

## Why the text is not written per method

The library has more than 150 orchestration names, and every one that runs an action has two overloads.
Writing each method's full contract would:

- repeat the same result-computation rules about a hundred times, so a change to one rule becomes a
  hundred edits, and a missed edit leaves a contradiction;
- hide the relation between variants. A reader who learns `allResultsFailFastOf` should recognize
  `mSupplyFailFastAsync` as the same policy over a different input, not read it as a new behavior.

So the contract is written **once**, on the method that owns it. Every other method states its own
function and points at the owner. The cost is that a reader follows one hop. That cost is paid on
purpose, and the rules below keep it to one hop.

## Four kinds of method

The shape is decided by the method's position in the classification, not by the author's taste.

### The policy methods: `*Of` and `*TupleOf`

These own the result-computation contract: which results are kept, what a failed or timed-out slot
contains, the order of the result, and the empty-input case. The text stays where it is.

No other method restates any part of that contract.

### The compound methods: `m*`, `thenM*`, `par*`, `thenPar*`, and the tuple `m*` forms

Two parts, in this order.

1. **The summary sentence states the function.** The subject is the method. It says what happens to
   the caller's actions or data, and what shape comes back. It must not name the JDK call the method
   delegates to.
2. **The pointer.** One `{@link}` to the policy method, then the fixed clause:

   ```text
   See the {@link X X} documentation for the rules of result computation.
   ```

The summary already states the function, so the block must not call itself a shortcut or a variant of
the policy method. `Shortcut to method` and `wraps …` belong to the old shape, where the first
sentence carried the implementation. Do not restore them.

When the name does not imply when the action runs or which executor it uses, that clause belongs in
the summary sentence, not in a third paragraph.

```java
/**
 * Applies the given function to every element concurrently and returns the results as a list,
 * failing fast if any application fails.
 * <p>
 * See the {@link CompletableFutureUtils#allResultsFailFastOf allResultsFailFastOf} documentation
 * for the rules of result computation.
 */
```

Do not write implementation verbs in the summary: `wraps input suppliers to CompletableFuture by
supplyAsync`, `wrapping each element's function computation into`, `by runAsync(Runnable)`. They say
how the method is built. Use them only where the mechanism is itself the contract, such as the
hand-over paragraph in [timeout-handover-rejection.md](timeout-handover-rejection.md).

#### What a compound method must not document

These facts have an owner elsewhere. Repeating them here is the duplication this document exists to
avoid, so a compound method carries none of them:

- **No `@param` tag of any kind, the `Executor` parameter included.** Parameter text lives on the
  policy method. This includes the type parameters, as
  [wording.md](wording.md#javadoc-tag-texts-and-links) already required.
- **Only `@since` on `par*` and `thenPar*`.** These methods carry no `@param`, `@throws`, `@return`,
  or `@see` tag — not even for the `Executor` parameter or the `null` arguments they reject. Do not add
  a tag to some of them: a partial set reads as though the other methods cannot throw or have a
  different contract, which is worse than a uniform absence.
- **No statement of result order.** `same order as the input` belongs to the `*Of` contract.
- **No statement of which pool a `par*` method uses when the `Executor` is omitted.** The class
  Javadoc of `CfParallelUtils` and the `*Ops` classes is the place for pool choice.

`then*` and `thenPar*` methods are the one exception for the executor: writing `using the default
executor of the caller stage` is allowed, because the caller cannot infer it from the name and it
describes behavior rather than construction.

### The container aliases: `IterableOps`, `TupleOps`, `CfIterableUtils`, and `CfTupleUtils`

These keep `Iterable variant of {@link ...}` / `Tuple variant of {@link ...}` as the whole block.

That is the complete function statement. The method is the same function over a different input
container; expanding it would copy the compound method's text into a second class. Do not "complete"
these blocks into a full description, and do not append a cost sentence to an `*AndForget` alias: the
alias carries the reference and nothing else.

One exception, because the referenced method cannot cover it. A tuple `AllSuccess` or `MostSuccess`
method has no `valueIfFailed` or `valueIfNotSuccess` parameter: the positions have different types,
so `null` is the only value a failed position can take. That is not visible from the referenced
method, and it is not obvious, so these blocks keep one extra paragraph stating that a failed
position contains `null`. Keep it there and nowhere else.

The reason to choose one container over another is in
[api-method-classification.md](api-method-classification.md#combinations-that-do-not-exist) and in
section 3.2 of the README, not here.

### `*AndForget`

**Self-contained. Must not reference a policy method.**

The policy methods document what the returned stage contains on failure. A `*AndForget` does not
return that stage, so the reference would send the reader to rules that do not apply. Reference the
failing case is fine only for the trigger, never for the result.

Four statements, in this order:

1. **What runs, and what is not returned.** The trigger, then the action.
2. **What "forget" drops.** When the method returns `void`, keep the parenthetical
   `and forgets (returns {@code void})`. When it returns the caller's stage, **must not** claim
   `returns {@code void}`: the method returns that stage. State that the action's own result and
   completion event are dropped instead.
3. **Where the exception goes.** The action's exception does not disappear. The library reports it
   through the swallowed-exception handler at WARN. A reader must be able to tell "forget" from
   "fail silently".
4. **The cost, last, in its own paragraph.** Write it only when the method really allocates less, and
   name the benefit before the detail:
   `Compared with {@code X}, this method has a small performance benefit: it allocates no …`.
   A method that delegates straight to the matching JDK call saves no allocation, so it carries no
   cost sentence at all. Do not write a sentence that only lists what is missing without naming the
   benefit, and do not turn the note into a recommendation. Which family gets which sentence is in
   [api-design.md](api-design.md#cost).

## Wording that the rest of the library already fixes

Link labels, tag description case, `@param` ordering, the type-parameter wording table, and the
strength of `must` / `should` / `may` / `will` are set by
[wording.md](wording.md#javadoc-tag-texts-and-links). Do not restate them here; follow them there.

## Checklist

1. **Place the method.** Its shape follows from its row in
   [api-method-classification.md](api-method-classification.md).
2. **Write the summary sentence.** Function, not construction. Add the trigger or executor clause if
   the name does not carry it.
3. **Add the pointer.** Exactly one `{@link}` to the owning policy method, with no `Shortcut to
   method` prefix.
4. **Remove what a compound method must not document.** No `@param`, no order, no pool choice. On
   `par*` and `thenPar*`, nothing but `@since` remains.
5. **For `*AndForget`, check the return type** before writing the void parenthetical, state where the
   exception is reported, and add the cost sentence only if the method really allocates less.
6. **Type parameters** follow [wording.md](wording.md#javadoc-tag-texts-and-links).
7. **Build the docs and check the links.** `doclint` runs with `-reference` disabled, so a broken
   `{@link}` does not fail the build. `scripts/check_api_docs.sh` is what catches it.
