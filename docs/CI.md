# CI without a machine of your own

The checks this repository needs are the jobs in `.github/workflows/build.yml`:
`build` (the mod jar and the package the launcher installs) and `test` (the
structural checks that need no game). They do not run today — every job answers
*"The job was not started because recent account payments have failed or your
spending limit needs to be increased"* — and **no self-hosted runner is part of
this repository**.

`.gitlab-ci.yml` mirrors the two jobs on GitLab.com's free plan: 400 compute
minutes a month, cost factor 1 for a small Linux runner. The free tiers that were
checked, and why the others do not fit, are written down once in
`Nebula-Installer/docs/CI.md`.

## What is in this branch

| GitLab job | GitHub job | What it runs |
| --- | --- | --- |
| `build` | `build` | `gradle build` on JDK 8 with Gradle 2.14.1, then `nebulaClientPackage` and `nebulaVerifyClientPackage`, and the ZIP of `build/client` |
| `test` | `test` | `nebulaVerify` and `checkBrandVersion` |

Java 8 comes from the `eclipse-temurin:8-jdk` image, and Gradle 2.14.1 is
downloaded once per job and kept in the cache, because the wrapper jar is not in
the repository — the same arrangement the GitHub job uses.

## How to run it

1. Create a GitLab account; nothing here creates one for you.
2. Import the GitHub repository (**Import project → GitHub**, or repository
   mirroring with a read-only GitHub token stored in GitLab).
3. Keep the instance runners enabled. Every job here is Linux, so no Windows
   fleet and no runner has to be installed anywhere.
4. Push a branch or open a merge request — the pipeline starts by itself.

## What is not verified

* No pipeline in this file has run: there is no GitLab account, so every job is
  **NOT RUN**. Nothing is claimed as a passing build.
* ForgeGradle 2.1 downloads the 1.8.9 mappings and libraries on every job that
  has a cold cache, which is where most of the time goes; the cache entry
  `gradle-2-14-1` keeps the distribution and `GRADLE_USER_HOME`.
* A cold `gradle build` is roughly 6–10 minutes, so 400 minutes cover about
  40 runs a month.
