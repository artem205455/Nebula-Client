# Handoff: client stored outside `mods/`, published as `1.8.9.jar`

## What the change is

Nebula Client is no longer installed into `<gamedir>/mods/`. It is one file,
`1.8.9.jar`, in the launcher's own folder:

```
<gamedir>/.nebula/client/1.8.9.jar        the mod
<gamedir>/.nebula/client/client.json       the launcher's record (unchanged)
<gamedir>/.nebula/client/client-files.json  the checksum manifest (unchanged)
```

The mechanism is FML 1.8.9's own: `launch.command` builds `-cp` from
`classpath`, and FML discovers `@Mod` classes on **every classpath entry** as
well as in `mods/`. The client jar is therefore appended to the class path the
launcher builds, so Forge really loads it and the player's own `mods/` is
untouched by it (`Core::run_step("launch")` → `Nebula.Minecraft launch.command`
→ `argv`, `cpp/Nebula/Modules/Minecraft/minecraft.cpp:728`).

## Done (committed)

**Nebula-Client** — `build.gradle`: `nebulaClientJar` copies the reobfuscated
jar `build/libs/NebulaClient-<version>.jar` to `build/dist/1.8.9.jar`;
`nebulaVerifyClientJar` checks the copy (entry point, `mcmod.info` version, no
`net/minecraft/**`); `nebulaClientPackage` assembles `build/client` as
`.nebula/client/1.8.9.jar` plus `nebula-files.json` (digest written from the
file on disk). `release.yml` and `release-preflight.yml` publish, sign and verify
`dist/1.8.9.jar` (`-format jar`).

## Not done — the exact next steps

1. **Nebula-Client** `release-preflight.yml`: its "Assemble and verify the
   client package" step still checks the old `build/client/mods/...` tree. Replace
   its body with the three `test -f` lines from `release.yml`'s staging step
   (`build/dist/1.8.9.jar`, `build/client/.nebula/client/1.8.9.jar`,
   `build/client/nebula-files.json`).
2. **Nebula-Launcher** `minecraft.cpp`:
   * `client_install_jar` writes `<gamedir>/.nebula/client/1.8.9.jar`
     (`relative = ".nebula/client/1.8.9.jar"`), removes the stale `mods/NebulaClient-*.jar`
     **and** older `.nebula/client/*.jar`, writes both records from the installed file;
   * `client_check` looks the jar up at that path;
   * `launch_command` takes a new `clientJar` argument and appends it to the
     `-cp` string after the profile's own entries (`cpp/…/minecraft.cpp:759–800`).
3. **Nebula-Launcher** `core.cpp`: `client_release`/`install_client_release`
   pass `jar` (the record's path) to `launch.command` as `clientJar`, so the run
   attaches the installed file; the selftest gains `client-relative` (the record's
   `jar` is `.nebula/client/1.8.9.jar`) and `launch-clientjar` (the argv
   contains it).
4. **Nebula-Installer** `internal/releaseserve/server.go` `allowedAsset`: accept
   `1.8.9.jar` for the client component next to `nebula-client-<version>.jar`
   (server tests: `TestClientJarIsServed…` extended with the new name).
5. **Tests and docs**: launcher selftest vectors above; client docs
   (`INSTALL-LAYOUT.md`, `README.md`) and launcher docs (`CONTRACT.md`,
   `MANUAL-TESTING-WINDOWS.md`, `CPP-PROGRESS.md`) updated to the new path.
6. **CI**: run `release-preflight`, `test`, `build` for the client, `ci.yml` for
   the installer, `cpp.yml` for the launcher; fix every failure from its full log.
