# Documentation conventions

## Principles

- **Single source of truth.** Explain each topic in one place. Summarize and link to it elsewhere.
  - **Keep implementation details in the code.** Especially local details
    that the code and its comments already explain. Do not restate the local mechanism.
- **Organize by reader task.** Give users, contributors and agents a clear starting point for what they need to do.
- **Progressive disclosure.** Put the main points first. Lead readers to details and rationale as needed.

## When sources disagree

A page can mix four kinds of statement. Keep them distinct.

- **Published contract.** What a caller of the target version may rely on.
- **Current implementation.** How the library does that today. An internals note records this.
- **Design decision.** A maintainer choice, including a combination that does not exist and the reason it does not.
- **Historical analysis.** How a defect was found or fixed. It explains the past.

Build facts come from the POM, scripts and CI. External behavior of the target version comes from
Javadoc, tests and source.

When Javadoc, tests and source disagree, produce a minimal counterexample and stop. Leave the
disagreement for the maintainer. A decision about compatibility, thread choice, exception or
cancellation semantics goes to the maintainer.

Keep a single source of truth, keep existing language versions aligned, and lead with the main points.
An ordinary reference still does not require reading every linked page recursively.

## When to extend, split or merge a page

Extend the page that already answers the reader's question. Keep related rules, their
rationale and examples together. In a conventions document, state the principles before
the specific rules and examples.

Split a page when readers need its parts for different tasks, not just because it is long.
For example, [choosing an orchestration method](../guide/orchestration.md#choose-by-input)
and [deciding where to add one](../design/api-method-classification.md#where-a-method-lives)
are different tasks. Merge pages that explain the same decision.

When a script, configuration file or source file defines a fact, link to it instead of
maintaining a second list. Keep runnable examples in Java source. Use short excerpts in
guides and link to the complete example.

## Where a topic belongs

Choose a directory under `docs/` by the reader's task, not the form of the content.
Keep the rules, procedures and checks for a task together.

- `guide/` — use cffu in an application, choose an API or migrate existing code.
- `completable-future/` — learn the JDK's `CompletableFuture` independently of cffu.
- `development/` — work on the Java library: understand its structure, write code,
  apply [annotations](../development/check-return-value.md), write [Javadoc](../development/javadoc.md),
  build and test.
- `design/` — understand a library-wide decision, its rationale and its limits.
- `conventions/` — follow rules that span source code, comments, API documentation and
  project documentation, such as [wording](wording.md) and documentation organization.
- `internals/` — investigate a particular implementation, proof or failure path.
- `assets/` — keep images and their editable sources together.

## Entry points and reading order

- The root [README](../../README.md) and [Chinese README](../../README_CN.md) introduce
  the library, give a self-contained quick start and point to the guides.
- The [documentation index](../README.md) helps readers find a topic. Describe each page
  briefly rather than repeating its contents. Add a directory README only if it serves
  a distinct reading need.
- Keep [AGENTS.md](../../AGENTS.md) limited to always-applicable constraints and task-specific
  reading instructions. State when to read a page and link directly to it. Humans and agents
  share the same project documentation.

Link from general rules to detailed analyses for readers who need them. An ordinary reference
does not require reading every linked page recursively.

## Languages

Keep existing language versions aligned by topic and link them to each other.
For paired user guides, use `topic.md` and `topic.zh-CN.md`. Share example sources and
dependency instructions. Do not add a translation just to make the directory symmetric.

## Adding, moving or removing pages

1. Update the documentation index and any task-specific reading instructions.
2. Update links to and from the affected pages, including heading anchors and references
   in source comments. Do not keep a page whose only content is a link to its replacement.
3. Run the [documentation checks](#documentation-checks).

## Documentation checks

With the `scripts/bash-buddy` submodule initialized and `rg`, `doctoc` and `lychee` on `PATH`, run:

```bash
scripts/update_md_toc.sh
lychee --offline --include-fragments --no-progress './*.md' './cffu-*/README.md' './docs/**/*.md'
```

Only files with a `START doctoc` marker get a generated table of contents.
[Strong CI](../../.github/workflows/ci.yaml) checks local links and fails if regeneration changes the tree.
