# Platform support

## Supported

* Windows 10 x64
* Windows 11 x64

These are the supported systems of the whole Nebula product. The client itself
is a Forge 1.8.9 mod: Java bytecode, with no native libraries of its own. It
uses LWJGL through Minecraft, and Minecraft supplies the natives for the
running architecture.

## Tested

* Windows 11 x64 only

The build checks compile the mod against Java 8 and the 1.8.9 mappings. No
Windows 10 or 32-bit test result exists.

## Windows 10 x86

The mod can be loaded in a 32-bit Forge 1.8.9 installation in principle: Java
8 exists in a 32-bit form and the mod contains no x64-only code. That is not a
supported Nebula configuration, because the Installer and Launcher that install
and start this mod are Wails v2 applications, and Wails v2 has no
`windows/386` target. The launcher also downloads an x64 Java 8 runtime from
Adoptium with a 2048 MB default heap, which a 32-bit JVM cannot take.

Supporting 32-bit Windows would require replacing both mandatory desktop
applications, not changing this mod. No feature is removed here to claim a
support level the product cannot deliver.

## Java 8 and Forge 1.8.9

The build requires JDK 8, Gradle 2.14.1 and ForgeGradle 2.1; a newer JDK cannot
compile against 1.8.9's mappings. The shipped artifact is a jar, not a native
executable: the launcher verifies its SHA-256 against the signed client manifest
and installs it as `<gamedir>/.nebula/client/1.8.9.jar`, which Forge 1.8.9 loads
from the class path. Updates replace that jar and its record only, with the same
architecture assumption as the rest of the product.

## Testing boundary

CI compiles and runs the structural checks on Linux with a provisioned JDK 8.
What the game actually draws requires a real Minecraft client and is a manual
test. Only Windows 11 x64 was available for that test.
