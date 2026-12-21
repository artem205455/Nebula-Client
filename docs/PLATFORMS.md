# Platform support

## Supported

* Windows 10 x64
* Windows 11 x64

These are the supported systems of the whole Nebula product. The client itself
is a Minecraft 1.8.9 mod for **Stein Loader**, on Stein Bridge: Java 25, LWJGL 3
and Stein GFX on **OpenGL 4.1+ core** (the primary graphics API; the graphics
driver must offer an OpenGL 4.1 core context). The mod has no native library of
its own; Stein Bridge supplies the engine and the game's libraries.

## Tested

* Windows 11 x64 only

The build compiles the mod against Java 25 and the 1.8.9 mappings. No Windows 10
or 32-bit test result exists.

## Windows 10 x86

A 32-bit Windows configuration is not supported: the Installer and Launcher are
x64 applications, and Stein Bridge's Java 25 runtime is the x64 one the Stein
installer provides. No feature is removed here to claim a support level the
product cannot deliver.

## Java 25, Stein Loader and OpenGL

The build requires JDK 25 and Gradle 9.8 (provided by the wrapper); the Stein
Gradle plugin downloads the SDK, the mappings and the game's own files. The
shipped artifact is `NebulaClient.steinmod`, not a native executable: the
launcher verifies its SHA-256 against the signed client manifest and installs it
inside the Stein runtime as
`<gamedir>/versions/1.8.9-SteinLoader/nebula/NebulaClient.steinmod`, extracts
its Stein Loader boot into `nebula/boot`, and Stein Loader loads the client as a
built-in mod; Stein Bridge starts Minecraft 1.8.9 on Java 25 and LWJGL 3 with
Stein GFX over OpenGL.

## Testing boundary

CI compiles and runs the structural checks and the headless checks on Linux with
JDK 25. What the game actually draws requires a real Minecraft client, Stein
Bridge, an OpenGL 4.1 context and a display, and is a manual test. Only Windows
11 x64 was available for that test.
