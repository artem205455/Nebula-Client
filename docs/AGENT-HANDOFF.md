# Handoff: the client is 1.8.9.jar, in the launcher's own folder

## What the change is

The launcher installs the client as `<gamedir>/.nebula/client/1.8.9.jar` and
attaches it to the launch command's class path, so the mod is never copied into
`mods/`. `1.8.9.jar` is the Nebula Client for Minecraft 1.8.9, not a vanilla
Minecraft jar: the game's own jar is `versions/1.8.9/1.8.9.jar`.

## Done, and where

`build.gradle`:

* `nebulaClientJar` copies the reobfuscated jar to `build/dist/1.8.9.jar`, and
  `nebulaVerifyClientJar` checks that copy: the entry point, `mcmod.info` with
  the version the build claims, and no `net/minecraft/` classes.
* `nebulaClientPackage` assembles the `format: zip` tree as
  `build/client/.nebula/client/1.8.9.jar` plus `build/client/nebula-files.json`,
  written after the copy from the file on disk. It carries nothing else: the
  launcher's allow list is exactly those two entries, and the launcher keeps its
  own copy of the manifest at `.nebula/client-files.json`.
* `nebulaClientZip` archives `build/client` as
  `build/dist/nebula-client-<version>.zip`, and `nebulaVerifyClientZip` requires
  exactly the two files, no `mods/` entry, and a jar inside it with the size and
  SHA-256 of `build/dist/1.8.9.jar`.
* `nebulaVerify` (CI's `test`) runs the source layout check, the release jar
  check (`nebulaClientJar`, `nebulaVerifyClientJar`), the package check and the
  ZIP check.

`.github/workflows/release.yml`:

* a release publishes three assets — `client-manifest.json`,
  `nebula-client-<version>.zip` and `1.8.9.jar` — and removes any other
  `nebula-client-*.zip` left under the rolling tag, because the server serves an
  asset by its name and a stale package is what installed the older layout;
* the manifest is signed and verified against `dist/1.8.9.jar` with
  `-format jar`, and its url, size and SHA-256 are checked against that file's
  own bytes, so the file that is signed is the file the launcher installs;
* `gradle nebulaVerify` runs before that, so the package and its checksum
  manifest are checked as well;
* after uploading, the job lists the release's assets, downloads them again and
  compares the size and SHA-256 with the built files, and verifies the manifest
  over the downloaded jar with the real client key;
* a jar that carries `.nebula/client/1.8.9.jar` or `nebula-files.json` is
  refused as a package, not published as the mod.

`.github/workflows/release-preflight.yml` does the same with a throwaway key,
refuses a ZIP that carries `mods/NebulaClient-<version>.jar`, and stages the jar
and the ZIP together.

Docs: `README.md`, `docs/INSTALL-LAYOUT.md`, `docs/BUILD.md` and
`docs/MANUAL-TESTING.md` state the path the launcher installs, the release's two
signed shapes, the record's fields, and what an update replaces and never
touches.

## Checks

`build.yml`: `build` (JDK 8, the mod jar, the compatibility package and the
staged jar) and `test` (`gradle nebulaVerify` and `checkBrandVersion`).
`security.yml` is gitleaks, and `release-preflight.yml` proves that a release can
be built, signed and read back before a tag exists.

## What is not verified

No Java 8, no Gradle and no Minecraft run happens outside CI, and no in-game run
happens anywhere automatic: `docs/BUILD.md#smoke-test` is the manual one, and
the launcher's `cpp/docs/MANUAL-TESTING-WINDOWS.md` §6 is the run that proves
Forge 1.8.9 loads this jar from the class path.
