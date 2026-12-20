# ItemForge (Fabric 1.21.11)

In-game item editor. Press **K** in a world to open it.

## Build the .jar
Requires JDK 21.
1. Easiest: generate a blank project at https://fabricmc.net/develop/template (Minecraft 1.21.11, Yarn, Java,
   mod id `itemforge`, package `com.itemforge`), then copy this project's `src/` folder over its `src/`.
   (This gives you the correct Gradle wrapper + Loom version.)
2. Or use this folder directly: install Gradle 9.x, run `gradle wrapper`, then `./gradlew build`.
3. Jar appears in `build/libs/itemforge-1.0.0.jar` (not the `-sources` one). Put it in `.minecraft/mods`
   with Fabric API.

If a version in gradle.properties is not found, copy the current ones from https://fabricmc.net/develop/.

## Use
Needs OP / cheats (it runs /give and /item replace for you). Works on any server, mod is client-only.

## Build on GitHub (no setup)
1. Create a new GitHub repo and upload everything in this folder (including the hidden `.github` folder).
2. Open the **Actions** tab. The "Build mod" workflow runs on every push (or click **Run workflow**).
3. When it finishes, open the run and download the **itemforge-jar** artifact (a zip containing the jar).
4. To get a permanent download, push a tag such as `v1.0.0`; the jar is attached to a GitHub Release.
