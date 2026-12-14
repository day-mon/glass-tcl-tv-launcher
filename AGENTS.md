# Working in this repository

An Android TV launcher: one app module, one process, no backend of its own.

## Before you change anything

```sh
cd launcher
./gradlew verify              # detekt + ktlint. Both are green; keep them green.
./gradlew testDebugUnitTest   # 38 JVM tests, Robolectric, no device needed
```

`verify` runs every detekt rule with the thresholds in `launcher/config/detekt/detekt.yml`, plus
ktlint with the style rules this project keeps (see the `ktlint_*` lines in `.editorconfig`). There is
no baseline. A finding is a bug in the change, not in the config — do not add a baseline, and do not
lower a threshold to get past a split you did not want to do.

## Structure

Packages are named for a **capability**, never for a layer. The full placement table, the dependency
rule and the naming conventions are in [docs/structure.md](docs/structure.md).

The short version: `ui/` mirrors `data/` and `model/`, feature by feature. Nothing in a feature package
is imported by a different feature package; `AppContainer.kt` is the only place that joins them.

## Comments

Explain *why*, never *what*. A comment that restates the code is deleted. Behaviour that would
surprise a reader — a device quirk, a measured number, a workaround for a specific television — keeps
one line explaining it.

## Commits

One change per commit, with the check that proves it in the message body.
