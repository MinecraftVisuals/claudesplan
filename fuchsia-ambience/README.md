# Fuchsia Ambience

A client-side Fabric mod for **Minecraft 1.21.11** that fills the air around you with glowing **purple stars** (every ~9th one is a shooting star with a trail). Works underground and in freecam.

## Install

1. Install Fabric Loader and Fabric API for 1.21.11.
2. Put the mod jar in `.minecraft/mods`.
3. Works in singleplayer and on servers (client-side only).

## Get the jar from GitHub

Every push is built automatically. Open the **Actions** tab, click the latest run, and download **fuchsia-ambience-jar** from *Artifacts*.

## Tweak it

Open `src/main/java/com/fuchsiaambience/FuchsiaAmbienceClient.java`. The settings are at the top: spawn rate, distance, height and drift speed.

The particle's look is `src/main/resources/assets/fuchsiaambience/textures/particle/fuchsia_glow.png`. Replace it with any PNG (64x64 recommended).

## Test it in-game

`/particle fuchsiaambience:fuchsia_glow ~ ~1 ~`

## License

MIT
