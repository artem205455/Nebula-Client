# CI without a machine of your own

The checks this repository needs are the jobs in `.github/workflows/build.yml`:
`build` (the mod jar and the package the launcher installs) and `test` (the
structural checks that need no game). They do not run today — every job answers
*"The job was not started because recent account payments have failed or your
spending limit needs to be increased"* — and **no self-hosted runner is part of
this repository**.

`.gitlab-ci.yml` mirrors the two jobs on GitLab.com's free plan: 400 compute
minutes a month, cost factor 1 for a small Linux runner. Every job is Linux, so
no Windows fleet and no machine of the owner is involved. The free tiers that
were checked are in `Nebula-Installer/docs/CI.md`.

## What is in this branch

| GitLab job | GitHub job | What it runs |
| --- | --- | --- |
| `build` | `build` | `gradle build` on JDK 8 with Gradle 2.14.1, then `nebulaClientPackage` and `nebulaVerifyClientPackage`, and the ZIP of `build/client` |
| `test` | `test` | `nebulaVerify` and `checkBrandVersion`, and `nebulaCosmeticsCheck` when the tree declares it |

Java 8 comes from the `eclipse-temurin:8-jdk` image, and Gradle 2.14.1 is
downloaded once per job and kept in the cache, because the wrapper jar is not in
the repository — the same arrangement the GitHub job uses.

## It tests the merged repository, not an older one

`nebulaCosmeticsCheck` belongs to the mod's cosmetics work and is not declared in
`build.gradle` of `main`. The step therefore asks the tree whether the task
exists: it runs the task when it does, and says out loud that the tree does not
declare it when it does not. A tree without the task is not reported as a
passing check, and a tree with it never skips it.

The rest is version-stable: JDK 8 and Gradle 2.14.1 are the toolchain 1.8.9
requires in both states, and no task name is invented.

## How to import the repository and run it

Pull mirroring is a Premium feature, so on Free the way in is the GitHub
importer, which copies every branch once:

1. Create a free gitlab.com account; no card is asked for.
2. **New project → Import project → GitHub**, authorize GitLab, grant it this
   private repository, and import it.
3. **Settings → CI/CD → General**: keep *Instance runners* on. Nothing is
   registered and nothing is installed.
4. **Build → Pipelines → Run pipeline**, choose the branch (`ci/gitlab-pipeline`
   first, then `main` after the fixes are merged).

The import is a snapshot: a later commit on GitHub is not pulled in on Free.

## What is not verified

* No pipeline here has run: there is no GitLab account, so both jobs are
  **NOT RUN**. Nothing is claimed as a passing build.
* ForgeGradle 2.1 downloads the 1.8.9 mappings and libraries on a cold cache,
  which is most of a job's time; a cold `gradle build` is roughly 6–10 minutes,
  so 400 minutes cover about 40 runs a month.
