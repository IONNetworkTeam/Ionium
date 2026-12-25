<img src="branding/icon-512.png" width="128">

# Ionium

> [!WARNING]
> Ionium is in very early development. Expect bugs, crashes and breaking changes between builds.
> The public ION Launcher can't run it yet, support is coming with ION Launcher v2.
> See [What you need](#what-you-need) if you want to try it anyway.

Ionium is Celeritas for Minecraft 1.8.9 Forge. [Celeritas](https://git.taumc.org/embeddedt/celeritas) is
embeddedt's fork of Embeddium, which goes back to the last open-source Sodium (0.5.11). It already ran on 1.8.9
through Ornithe, but nobody plays 1.8.9 on Ornithe, so we built a Forge version for the ION Network client.

We're not connected to CaffeineMC or the Celeritas project. If something breaks, open an issue here and please
don't bother them with it.

## Is it any good?

It's an early beta. It renders the same as vanilla as far as we've seen, but it hasn't had many hours of real play
yet, so expect to find things.

Ionium started out as a terrain renderer. It now also draws entities, text, signs, banners and item models itself,
which is where most of the frame time goes on a busy server. Numbers from our test machine (GTX 1050 Ti, 1600x900,
render distance 12, Forge), measured with our IoniumBench harness as average
fps / 1% low:

| Scene | Vanilla | OptiFine | Ionium |
|---|---:|---:|---:|
| Standing still, forest and hills | 334 / 227 | 592 / 362 | 635 / 494 |
| Turning the camera | 280 / 161 | 584 / 320 | 764 / 463 |
| Flying, chunks streaming in | 336 / 108 | 420 / 101 | 666 / 245 |
| Lobby with 80 players and holograms | 51 / 32 | 65 / 37 | 239 / 117 |

The vanilla and OptiFine runs are a day older than the Ionium ones, so don't read much into small differences.
The terrain scenes are limited by the graphics card on that machine; a faster card gains more.

## Settings

Options > Video Settings opens Ionium's settings screen, which is the Sodium layout you may know from newer
versions. Hold Shift while clicking Video Settings to get the vanilla screen, in case another mod adds its
settings there.

The Ionium page has a switch for each thing Ionium does beyond terrain. They apply right away and are saved to
`config/ionium.properties`:

| Switch | What it does |
|---|---|
| Batch Entity Models | Draws all entity models of a frame together |
| Instanced Entity Models | Builds the models on the graphics card from one shared cube (needs OpenGL 3.3) |
| Entity Culling | Skips entities in chunks you can't see |
| Batch Block Entity Models | Draws the models of chests, skulls, banners and enchanting table books together |
| Cache Text | Keeps name tags, sign text and HUD text on the graphics card |
| Fast Banner Textures | Builds banner patterns without the stutter |
| Animate Only Visible Textures | Only animates water, lava, fire and so on while they're on screen |
| Fast Particles | Looks up particle light once per tick, writes particles in one go and skips the ones outside the view |
| Vanilla Chunk Lighting | Lights chunks the vanilla way instead of with the Forge light pipeline, about twice as fast |
| Fast Block Renderer | Builds the blocks of a chunk with the block renderer of Ionium, so chunks load faster |

## If something looks wrong

1. Turn the switches on the Ionium page off one at a time until it goes away.
2. Press F3 and take a screenshot. The right side shows the Ionium version, how entity models are drawn and
   which switches are off.
3. [Open an issue](https://github.com/IONNetworkTeam/Ionium/issues) with the screenshot, the switch that fixed it
   and your `logs/latest.log`.

Known limits of the beta:

- OptiFine doesn't work together with Ionium. The game tells you so at startup and closes.
- We've only tested on NVIDIA under Linux, natively and through Mesa's Zink. AMD, Intel, Windows and macOS are
  untested. On drivers without OpenGL 3.3 the entity models fall back to plain batching by themselves.
- Not tested next to other 1.8.9 mods that change rendering (Patcher, custom font mods, cosmetics mods). Text
  drawn by a mod's own font renderer and entity renderers from mods are left to those mods.
- With Vanilla Chunk Lighting on, a few partial blocks and plants are shaded like in vanilla, not like in Forge.

## What you need

This won't run on a normal Forge 1.8.9 install. Like Celeritas on other old versions it needs Java 21 and LWJGL 3,
so you need:

- Java 21
- [RetroFuturaBootstrap](https://github.com/GTNewHorizons/RetroFuturaBootstrap) in place of LaunchWrapper; we use
  [8to25](https://github.com/Oondanomala/8to25) for that
- LWJGL 3 from the launcher, plus the LWJGL 2 compatibility layer that ships with
  [ION Client](https://github.com/Juli0q/IONClientMod)

[ION Launcher](https://launcher.ion-network.de) v2 will set all of this up for you, but it isn't public yet.
The current release can't start Ionium, so for now you have to set it up yourself, for example in
[Prism Launcher](https://prismlauncher.org). If something is missing, Ionium shows a message saying what's
wrong when the game starts.

## Setting it up yourself

If you'd rather use your own launcher, Prism Launcher (or MultiMC) works. The official Minecraft Launcher and
CurseForge can't replace LWJGL 2, so they won't work.

### Prism Launcher and MultiMC

Start from a normal Forge 1.8.9 instance, then:

1. Follow [8to25's setup](https://github.com/Oondanomala/8to25#installation): in the instance's **Version** tab,
   replace the `Minecraft` and `Forge` entries with 8to25's `net.minecraft.json` and `net.minecraftforge.json`,
   and add its Java arguments under **Settings > Java**.
2. Edit the `Minecraft` entry again and switch it from LWJGL 2 to LWJGL 3. Near the bottom, replace
   ```json
   "requires": [{ "suggests": "2.9.4-nightly-20150209", "uid": "org.lwjgl" }]
   ```
   with
   ```json
   "requires": [{ "suggests": "3.3.3", "uid": "org.lwjgl3" }]
   ```
3. Pick Java 21 or newer for the instance.
4. Put [8to25](https://github.com/Oondanomala/8to25/releases), [ION Client](https://github.com/Juli0q/IONClientMod)
   (it brings the LWJGL 2 compatibility layer the game needs on top of LWJGL 3) and Ionium in the `mods` folder.
5. On Linux, set `useNativeTransport:false` in `options.txt` or you can't join servers.

## Building

You need JDK 21.

```sh
./gradlew -Pceleritas_target_versions=1.8.9 :forge189:packageJar
```

The jar lands in `build/libs/<version>/`.

There's no Forge-specific code here. The `forge189` project takes the Ornithe 1.8.9 jar, remaps it from Ornithe's
Calamus names to Forge's SRG names (Mixin targets included, see `forge189/src/remapper`), bundles fastutil because
1.8.9 doesn't ship it, and writes a Forge manifest.

Changes compared to Celeritas:

- the Forge build in `forge189/`
- the mixin plugin and the entry point no longer need Fabric Loader. On Forge we skip two mixins: `MinecraftMixin`
  only fixes Beta 1.7.3 windows, and `ChunkCacheMixin` tracks the server's chunks, which only matters before 1.3
- entities, text, signs, banners, item models and texture animation are drawn by Ionium on 1.8.9 (see Settings)
- a settings screen for 1.8.9, built on the options code Celeritas already has for newer versions
- F3 says "Ionium Renderer". Packages and the mod id are unchanged so we can keep merging from upstream
  (remote `upstream`, https://git.taumc.org/embeddedt/celeritas)
- our icon in `branding/`, drawn by `make_icon.py`

The original README is still there as [README.celeritas.md](README.celeritas.md).

## License

LGPL-3.0, same as Celeritas (`COPYING`, `COPYING.LESSER`). Thanks to embeddedt and everyone who worked on
Celeritas, Embeddium, Sodium up to 0.5.11 (CaffeineMC), Iris 1.7, Reese's Sodium Options (MIT) and bitraster.
The Forge jar also bundles fastutil (Apache-2.0) and JOML (MIT). Nothing here comes from Sodium 0.6 or later,
which isn't open source.
