# 1.8.9 World Slice (Phase A of the fast block renderer) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Mesh 1.8.9 chunk sections from a thread-local copy of the surrounding block, light, biome and block-entity data instead of reading live chunks through vanilla's WorldRegion, and serve biome tints from a per-slice cache.

**Architecture:** Mirror the 1.12 module: on the render thread `WorldSlice.prepare` acquires `ClonedChunkSection`s for the 3x3x3 sections around the target from a time-bounded `ClonedChunkSectionCache`; each chunk-builder worker owns one `WorldSlice` that unpacks those clones into flat arrays and implements vanilla's `WorldView` interface, so the unmodified vanilla block renderer (and Forge's lighter) read from arrays. A mixin routes `BiomeColors.getColor` to the slice's `BiomeColorCache`. The block renderer itself is unchanged in this phase; replacing it is Phase B.

**Tech Stack:** Java 21, Stonecutter version comments (`//? if >=1.8`), Mixin, Feather-mapped 1.8.9 (Ornithe), remapped to SRG by `forge189`. Common classes reused: `org.embeddedt.embeddium.impl.biome.BiomeColorCache`, `impl.util.position.SectionPos`, `impl.util.PositionUtil`.

**Spec:** the design discussion in this session (summarised in the Goal/Architecture above and in `~/.claude/.../memory/sodium-port-survey-2026-10-20.md`). Reference implementation: `forge122/src/main/java/org/taumc/celeritas/impl/world/` and `.../mixin/core/terrain/BiomeColorHelperMixin.java`.

## Global Constraints

- All new 1.8-only code in `ornithe/` is wrapped in `//? if >=1.8 { /* ... */ //?}` exactly like `EntityGatherer.java`; the module also builds for 1.2.5, b1.7.3, b1.8.1 and 1.7.10 and must keep compiling there.
- No apostrophes inside version-gated comment blocks (breaks the 1.8.9 compile; see memory `stonecutter-apostrophe-pitfall`).
- No Forge classes referenced at compile time in `ornithe/`; Forge-only members go through `ForgeCompat` method handles.
- Rendering output must be identical to the current build; this phase changes only where data is read from.
- Commit style: conventional commits, human tone, no em dashes, `Assisted-by:` trailer plus the Claude co-author line (memory `commit-style`).
- Do not run IoniumBench or any benchmark while the machine is used for ML training (user instruction, 2026-10-20).

## Review Focus

1. A section whose vanilla `WorldChunkSection` is null (all air) must still report sky light 15 above the heightmap and 0 below it, otherwise faces under overhangs next to empty sections go bright. Test: `ClonedChunkSection` unit of the sky rule in Task 2.
2. Blocks with `usesNeighborLight()` (stairs, slabs, farmland) must take the max of their six neighbours, else they render dark. Test: `LightRules` test in Task 1.
3. In a dark dimension (Nether, End) sky light must read 0 everywhere, including for `usesNeighborLight` blocks. Test: `LightRules` test in Task 1.
4. A block entity created lazily on the main thread after the clone must still be rendered: `populateTileEntities` has to run before cloning. Covered by ordering in Task 5; verify in-game that chests and signs appear on first load.
5. Models asking for blocks outside the 3x3x3 clone must get air, never a live chunk read off-thread. Test: `WorldSlice.getBlockState` out-of-range unit in Task 3.

---

### Task 1: Pure light rules helper with tests

**Files:**
- Create: `common/src/main/java/org/embeddedt/embeddium/impl/world/LegacyLightRules.java`
- Test: `common/src/test/java/org/embeddedt/embeddium/impl/world/LegacyLightRulesTest.java`

**Interfaces:**
- Produces: `public static int packLightColor(int sky, int block, int ambient)` returning `sky << 20 | max(block, ambient) << 4` (vanilla `World.getLightColor` layout).
- Produces: `public static int maxOfNeighbours(int self, int west, int east, int up, int down, int north, int south)` returning the maximum, used for `usesNeighborLight` blocks (vanilla ignores `self` and takes the six neighbours; keep the parameter order).
- Produces: `public interface LightSampler { int get(int x, int y, int z); }` and `public static int neighbourLight(LightSampler sampler, int x, int y, int z)` which applies `maxOfNeighbours` over the six offsets.

- [ ] **Step 1: Write the failing test**

```java
class LegacyLightRulesTest {
    @Test void packsSkyHighAndBlockLow() { assertEquals(15 << 20 | 7 << 4, LegacyLightRules.packLightColor(15, 7, 0)); }
    @Test void ambientRaisesBlockLightOnly() { assertEquals(0 << 20 | 9 << 4, LegacyLightRules.packLightColor(0, 3, 9)); }
    @Test void neighbourLightTakesMaxOfSix() {
        int[][][] grid = ... // 3x3x3, centre 0, east 12, others 4
        assertEquals(12, LegacyLightRules.neighbourLight((x,y,z) -> grid[x+1][y+1][z+1], 0, 0, 0));
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew -Pceleritas_target_versions=1.8.9 :common:test --tests '*LegacyLightRulesTest*'`
Expected: compilation failure, class missing.

- [ ] **Step 3: Implement `LegacyLightRules`** (pure static methods, no Minecraft imports).

- [ ] **Step 4: Run the test and make sure it passes**

- [ ] **Step 5: Commit** `feat(common): add legacy light colour rules helper`

### Task 2: Cloned chunk sections and their cache (1.8.9)

**Files:**
- Create: `ornithe/src/main/java/org/taumc/celeritas/impl/world/cloned/ClonedChunkSection.java`
- Create: `ornithe/src/main/java/org/taumc/celeritas/impl/world/cloned/ClonedChunkSectionCache.java`
- Modify: `ornithe/src/main/java/org/taumc/celeritas/impl/world/cloned/ChunkRenderContext.java` (replace the record stub, keep the pre-1.8 constructor `ChunkRenderContext(SectionPos)` working)

**Interfaces:**
- Produces: `ClonedChunkSection(World world, int x, int y, int z)` copying `char[] blockStates` (null when the vanilla section is null), `byte[] blockLight`, `byte[] skyLight` (null in dark dimensions or when the storage is null), `int[] heightMap` (copied only when the section is null, from `WorldChunk.getHeightmap()`; pin the Feather name while implementing), `Biome[256]` via `world.getBiome(pos)` per column at y=100 like 1.12, and `Short2ObjectMap<BlockEntity>` filtered from `chunk.getBlockEntities()`.
- Produces: `BlockState getBlockState(int x,int y,int z)` decoding through `Block.STATE_REGISTRY.get(char)` with `Blocks.AIR.defaultState()` for id 0 or null section; `int getLight(LightType type, int x,int y,int z)` applying: null section -> `type == SKY && y+minY >= heightMap[z<<4|x] ? 15 : 0`; sky storage null -> 0; `Biome getBiome(int x,int z)`; `BlockEntity getBlockEntity(int x,int y,int z)`; `SectionPos getPosition()`; timestamps as in 1.12.
- Produces: `ClonedChunkSectionCache(World)` with `acquire(x,y,z)`, `invalidate(x,y,z)`, `cleanup()` identical to the 1.12 class (512 entries, 5 s).
- Produces: `ChunkRenderContext(SectionPos origin, ClonedChunkSection[] sections, int minX,int minY,int minZ,int maxX,int maxY,int maxZ)` with getters `getOrigin()`, `getSections()`, `getMinX()`...`getMaxZ()`; under 1.8 only.

- [ ] **Step 1: Write the sky-light rule as a unit test** on a tiny pure helper `ClonedChunkSection.skyLightForEmptySection(int worldY, int heightAtColumn)` returning 15 or 0, in `common` next to Task 1 helper if it must stay MC-free: put it in `LegacyLightRules.skyLightAboveHeightmap(int y, int height)` and test `assertEquals(15, ...(64, 64)); assertEquals(0, ...(63, 64));`.
- [ ] **Step 2: Run, see it fail, implement, run, see it pass.**
- [ ] **Step 3: Implement the three classes.**
- [ ] **Step 4: Compile the 1.8.9 Ornithe target**

Run: `./gradlew -Pceleritas_target_versions=1.8.9 :ornithe:1.8.9:compileJava` (confirm the exact task name with `./gradlew -Pceleritas_target_versions=1.8.9 tasks --all | grep -i compileJava` first).
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit** `feat(ornithe): clone 1.8.9 chunk sections for off-thread meshing`

### Task 3: WorldSlice for 1.8.9

**Files:**
- Create: `ornithe/src/main/java/org/taumc/celeritas/impl/world/WorldSlice.java`
- Create: `ornithe/src/main/java/org/taumc/celeritas/impl/world/biome/BiomeColorCache.java`
- Modify: `ornithe/src/main/java/org/taumc/celeritas/impl/compat/ForgeCompat.java` (add `isSideSolid`)

**Interfaces:**
- Consumes: Task 2 classes, `LegacyLightRules` from Task 1, common `BiomeColorCache<BIOME, RESOLVER>`.
- Produces: `public class WorldSlice implements WorldView` with
  - `public static ChunkRenderContext prepare(World world, SectionPos origin, ClonedChunkSectionCache cache)` returning null when the origin section is null or empty (same early-out as 1.12).
  - `public WorldSlice(World world)`; `public void copyData(ChunkRenderContext ctx)` unpacking `BlockState[4096]` per section for the full 3x3x3 (no volume clipping; simpler than 1.12 and the data is already cloned); `public void reset()`.
  - `BlockState getBlockState(BlockPos)`, `BlockState getBlockState(int x,int y,int z)` returning `Blocks.AIR.defaultState()` outside the 3x3x3 (Review Focus 5), `BlockState getBlockStateRelative(int,int,int)`.
  - `boolean isAir(BlockPos)`; `BlockEntity getBlockEntity(BlockPos)`; `Biome getBiome(BlockPos)`; `Biome getBiome(int x,int y,int z)`; `boolean isEmpty()` -> false; `int getDirectSignal(BlockPos, Direction)` delegating to `block.getDirectSignal(this, pos, state, dir)`; `WorldGeneratorType getGeneratorType()` from the world.
  - `int getLightColor(BlockPos pos, int ambient)`: outside range -> `packLightColor(defaultSky, 0, ambient)`; else sky via `isDark ? 0 : neighbourRule`, block via neighbour rule, using `LegacyLightRules`.
  - `int getBlockTint(BlockPos pos, BiomeColors.ColorProvider provider)` through the biome cache (blend radius 1).
  - `public boolean isSideSolid(BlockPos pos, Direction side, boolean fallback)` (Forge interface method, plain method here) -> `ForgeCompat.isSideSolid(block, this, pos, side, fallback)`.
- Produces: `ForgeCompat.isSideSolid(Block block, WorldView world, BlockPos pos, Direction side, boolean fallback)` using a handle to Forge's `Block.isSideSolid(IBlockAccess, BlockPos, EnumFacing)`; without Forge returns `block.isOpaqueCube()`.
- Produces: `org.taumc.celeritas.impl.world.biome.BiomeColorCache extends common BiomeColorCache<Biome, BiomeColors.ColorProvider>` resolving with `provider.getColor(biome, cursorPos)`.

- [ ] **Step 1: Implement; compile the 1.8.9 target** (same command as Task 2).
- [ ] **Step 2: Commit** `feat(ornithe): add a WorldSlice snapshot for 1.8.9 chunk meshing`

### Task 4: Biome tint mixin

**Files:**
- Create: `ornithe/src/main/java/org/taumc/celeritas/mixin/core/BiomeColorsMixin.java`

**Interfaces:**
- Consumes: `WorldSlice.getBlockTint`.
- Produces: `@Inject(method = "getColor(Lnet/minecraft/world/WorldView;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/client/world/color/BiomeColors$ColorProvider;)I", at = @At("HEAD"), cancellable = true)` returning the slice tint when `world instanceof WorldSlice`; whole class under `//? if >=1.8`. The mixin list is discovered by the plugin from the package, so no JSON edit.

- [ ] **Step 1: Implement; compile.**
- [ ] **Step 2: Commit** `perf(ornithe): serve biome tints from the slice cache on 1.8.9`

### Task 5: Wire the slice into the section manager, build context and meshing task

**Files:**
- Modify: `ornithe/src/main/java/org/taumc/celeritas/impl/render/terrain/PrimitiveRenderSectionManager.java`
- Modify: `ornithe/src/main/java/org/taumc/celeritas/impl/render/terrain/compile/PrimitiveChunkBuildContext.java`
- Modify: `ornithe/src/main/java/org/taumc/celeritas/impl/render/terrain/compile/task/ChunkBuilderMeshingTask.java`

**Interfaces:**
- Consumes: `WorldSlice.prepare`, `ClonedChunkSectionCache`, `ChunkRenderContext` getters.
- Produces: `PrimitiveChunkBuildContext.getWorldSlice()` (1.8 only); manager field `sectionCache`, `scheduleSectionForRebuild` override calling `invalidate`, `updateChunks` override calling `cleanup`, `createRebuildTask` calling `populateTileEntities` first, then `WorldSlice.prepare`, returning null when prepare does.
- Meshing task 1.8 branch: `slice.copyData(context)`; block state via `slice.getBlockStateRelative`; block entity via `slice.getBlockEntity`; `renderBlocks.tessellate(blockState, blockPos, slice, tesselator)`; after the loop `slice.reset()`. Pre-1.8 branches untouched.

- [ ] **Step 1: Implement; compile the 1.8.9 target; also compile one older target** (`-Pceleritas_target_versions=1.7.10`) to prove the gates hold.
- [ ] **Step 2: Build the Forge jar**

Run: `./gradlew -Pceleritas_target_versions=1.8.9 :forge189:packageJar`
Expected: BUILD SUCCESSFUL, jar in `build/libs/<version>/`. The remapper must not warn about `BiomeColorsMixin` or `WorldSlice`.

- [ ] **Step 3: Commit** `perf(ornithe): mesh 1.8.9 sections from a cloned world slice`

### Task 6: In-game check (deferred until the machine is free)

- [ ] Load a world with the new jar; confirm chests, signs and banners show on first load, grass and water tint look as before, stairs and slabs are not dark, Nether is unchanged.
- [ ] Only once ML training is done: `ioniumbench` flyover A/B against the previous jar via `--config`.
