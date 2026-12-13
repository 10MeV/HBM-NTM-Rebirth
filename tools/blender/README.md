# Blender → HBM animated OBJ

Requires Blender 5.3 (bundled `bpy` and NumPy). Run from the repository root:

```powershell
& 'D:/Blender/blender-5.3.1-windows-x64/blender.exe' --background --factory-startup --disable-autoexec `
  --python tools/blender/export_hbm_animation.py -- assets-source/blender/euv_lithography.blend `
  --output .gradle-codex-euv/export
& 'D:/Blender/blender-5.3.1-windows-x64/blender.exe' --background --factory-startup --disable-autoexec `
  --python tools/blender/verify_hbm_animation.py -- assets-source/blender/euv_lithography.blend `
  .gradle-codex-euv/export
```

The current EUV GUI is the exact user-supplied replacement from
`Downloads/光刻其他机器/光刻其他机器/gui_euv_lithography.png` (2026-12-12).
Copy it unchanged to the archived GUI source and published texture. The central
frame is the recipe-button background. Do not run the historical
`prepare_euv_gui.py` mask-erasure step on this revision.

The exporter writes `euv_lithography.obj`, ordinary `BusAnimation` data in
`euv_lithography.animation.json`, and the companion visibility/material rail
`euv_lithography.scene.json`. Use the atlas step below before publishing.
Published assets are checked in and do not depend on Blender or datagen at runtime.

### Machine texture atlases and observation glass

The exporter fits the supplied amber panes into their frames in local coordinates
using `hbm_windows.py`. The allowance is 1/1024 block. It only changes exported
glass positions. The source files, transform buses, normals, transparency, UV
coordinates and triangle order stay intact at this step.

After source verification run the following with Blender's bundled Python and
NumPy. Use a separate empty output directory for each machine.

```powershell
& 'D:/Blender/blender-5.3.1-windows-x64/5.3/python/bin/python.exe' tools/blender/hbm_atlas.py `
  .gradle-codex-euv/export .gradle-codex-euv/packed --name euv_lithography
```

Copy the packed OBJ, scene, animation and any meshframes or UV frames to
`src/main/resources/assets/hbm_ntm_rebirth/models/machines/`. Publish only the
packed `textures/atlas.png` under `textures/models/machines/<name>/` in the same
asset root. Remove superseded bake images belonging to the previous export.
The input must be an unpacked Blender export with its original PNG files.

The packer takes the union of the UV bounds of all triangles and evaluated
states, including one texel of repeat padding. It keeps source RGBA bytes,
discards unused areas and shares identical crops. Static OBJ groups use baked
atlas UVs. Animated opaque material states and evaluated meshes use
`atlas_uv` [U scale, V scale, U offset, V offset] after the OBJ V flip.
The client reads these transforms during reload and uses the shared render
backend. Transparent parts retain baked UVs and the existing sorted alpha path.
Material timing, interrupted lamps, bus animation and meshframes are preserved.
The old material format without `atlas_uv` still uses identity UVs. Resource
packs targeting the individual generated PNG names need to adopt the atlas.

The EUV wafer rail uses an `euv_lithography.uvframes` companion. The packer
clips the wafer's source triangles to 32-pixel UV tiles, preserving the
surface and source normals. Each tile includes a one-pixel repeat border
copied from the source. Identical padded tiles across the 138 source states
share atlas space. The packer checks every padded texel and each clipped
triangle's coverage and winding. The client prepares all tile variants and
complete draw batches during resource reload, shares them across machine
instances, and submits each wafer through the ordinary OBJ backend. It
keeps the original OBJ part as the spatial lighting domain.

The current adapter was implemented against the supplied EUV file: object TRS,
flattened parents, affine shape keys, visibility, nearest image sampling, simple
UV/vector/math/mix nodes and material animation. Unsupported modifiers,
non-affine shape keys and unsupported material nodes fail explicitly. This is
not a general Blender PBR renderer or a skinned-mesh exporter. Source frame
evaluation is sampled at its authored FPS, with accumulated millisecond
rounding; material rails hold until the next source frame. The radial wafer
shader is baked at 512×512. Positive source emission maps to Minecraft
fullbright, and the game's own lighting remains authoritative.

Per user instruction, `Studio_Ground`, non-mesh presentation helpers and
`Logistics_*` external test conveyors are omitted. The input `.blend` is never
saved or edited. Verification compares evaluated visible vertices against the
serialized HBM timeline over all 2160 source frames.

The runtime uses the existing optimized `LegacyWavefrontModel` backend and
`LegacyBusAnimation`, with machine time independent of the gun speed setting.
Scenes participate in the existing resource reload and texture preload path.
The engineering contract and latest validation are recorded in
`工程记录/机器移植/2026-12-11-euv-blender-animation.md`.


Other supplied fixed machines use the same exporter with `--name silicon_crystal_grower`,
`--name wafer_saw`, `--name wafer_dicer`, or `--name ultrapure_water_machine`.
`--exclude ExactObjectName` omits a source presentation helper (water uses
`--exclude Preview_Ground`). Verification accepts the same `--name`.

The semiconductor sources add evaluated Boolean/geometry-node topology and named UV
layers. Affine named UV maps are proven against each material's source face loops;
object-dependent mappings get separate source-derived material instances. Source
files are still never saved. Permanently hidden tool meshes are omitted.

Topology-changing parts carry `geometry_frames` in the scene and compressed
`.meshframes` data. Publish the scene, mesh and animation from the same export.
The scene retains the original state IDs and timings. Each vertex has eight float32
components in triangle-loop order, `position.xyz, normal.xyz, uv.xy`.
Evaluated local geometry is converted to the
same Minecraft axes as OBJ. OBJ and binary data both flip V once in the runtime.
Source visibility and source-authored FPS control frame selection; no approximate
shape scaling or dropped Boolean modifier is permitted. Verification compares all
evaluated position/normal/UV float32 values and separately verifies serialized TRS
against Blender at integer milliseconds. The source high-speed blade requires a
matrix reconstruction tolerance of 1e-3, but published animation still must satisfy
the final 0.004-block vertex tolerance.

### HBM mesh frames v3

`hbm_meshframes.py` writes the ASCII magic `HMF3` and one CRC32-checked XZ stream.
The decompressed stream uses the original HMF2 layout and
starts with the little-endian uint32 state count. Each block groups up to 96
equal-length states. Its header holds four little-endian uint32 counts (states,
vertices, distinct component tracks, distinct float bit patterns), followed by
the original uint32 state IDs. The remaining arrays use wrapping uint32 deltas
encoded with ZigZag and unsigned LEB128, starting each row at zero.

1. Eight rows of track indices, one per component in vertex order. Only identical
   sequences of float bits share an index.
2. One sorted palette of raw float32 bits.
3. One row of first-state palette indices in track order.
4. For each track, subsequent palette indices relative to the previous state,
   starting from the first-state index.

The exporter checks every reconstructed state against its original bytes.
The verifier and Java reader also accept HMF2 with a zlib stream and the original
`[offset, compressed_length]` table with one zlib stream per state.
Use `repack_v2` to convert existing HMF2 files without re-exporting geometry.
Update the associated scene's geometry format to `hbm-meshframes-v3`.
Linear motion channels may reference shared
`tracks` arrays. Integer deltas in units of 1e-8 are used only if the original
double values round-trip bit for bit. Otherwise the whole channel retains its
original keys, including signed zero. Durations stay in integer milliseconds.

The model reload listener expands all tracks and meshes on its background
executor and publishes the scenes together. Each scene retains the decoded
values and shared lookup tables until reload. The 32-entry CPU draw batch cache
can evict a batch without evicting any decoded data. Drawing continues through
the shared OBJ backend, including its opaque mesh cache and ordered alpha path.

`verify_hbm_animation.py --start-frame N --end-frame M` verifies an explicit source
slice and writes a distinct range-named report. `--transforms-only` verifies the
full serialized TRS while temporarily disabling source modifiers in memory, and
also checks every compressed mesh state's count, layout and finite values; it
does not claim an independent source-geometry comparison. Use full verification
or explicit source sample reports for independent evaluated topology comparison.

`--sample-frames 1,241,4321,8000,8640` selects independent evaluated source
samples and writes `animation-verification-samples.json`; reported `frames` and
`sample_frames` explicitly distinguish samples from a full-frame verification.
The delivered CZ window meshes require source sharp-edge corner normals even
though `has_custom_normals` is false. Both static OBJ and evaluated mesh export
therefore read `mesh.corner_normals` for smooth faces and triangle normals for
flat faces; runtime frame submission preserves those normals.
