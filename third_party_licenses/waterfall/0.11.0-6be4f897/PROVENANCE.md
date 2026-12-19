# Waterfall 0.11.0 chemical rocket plume partition

## Identity and fixed evidence

- Project: Waterfall, https://github.com/KSPModStewards/Waterfall (formerly post-kerbin-mining-corporation/Waterfall).
- Release: `0.11.0`; installed `Waterfall.version` declares `0.11.0.0`, KSP 1.8–1.12.
- Release URL: https://github.com/KSPModStewards/Waterfall/releases/tag/0.11.0.
- Source tag `0.11.0` resolves to commit `6be4f897ad86577c6ce2c17e6da0848b14d5250a`.
- Release archive `Waterfall-0.11.0.zip` SHA-256: `6105d6e5204af8690c505ff871102db5ed076a64461f382324dd92fa170b1b46`.
- Checked on 2026-12-09 from the user's KSP installation and canonical pinned release/source archives. `release-metadata.json`, `tag-metadata.json`, and `source-hashes.json` preserve machine-readable evidence.
- Contributors: Waterfall contributors including Nertea, Zorg, KnightofStJohn, Nessus and other authors named in the original README and preserved template header comments. No KSPIE engine configuration is used in this chemical-plume selection.

## Use and changes

- Classification: `adapted` configuration data, shader defaults, texture format conversion and decoded meshes; `verbatim` original source/configuration/model/texture snapshots in `upstream`.
- Target: Minecraft 1.20.1 / Forge 47.4.28, mod `text`, Java 21 runtime with Java 17 class files.
- Selection: K13, K05, K06, M01, M03, M06, H05, H06, G01 and G05 from the 2026-12-09 selection report: ten chemical engine templates, 133 original EFFECT nodes.
- Configuration conversion is a lossless node tree preserving repeated properties, all material settings, source order, modifier combinations, transform targets, controller names, all curve keys and their tangents. It does not collapse every template into a generic particle emitter.
- Texture conversion: DDS/PNG/TGA loaded with Pillow and saved to PNG without pixel editing; each converted RGBA buffer is verified against its decoded source buffer.
- Mesh conversion: original Unity left-handed xyz and xyzw quaternion coordinates; positions, normals, vertex colors, UV/UV2, tangents and submesh triangle indices retained. Model hierarchy, local transformations, light nodes, material defaults, bone names/weights and row-major bind poses retained. The offline decoder's Blender axis/winding conversion is explicitly undone.
- Original model root offsets are preserved as evidence; Waterfall's MODEL position/rotation/scale override those root offsets at runtime, as proven by `WaterfallModel.ApplyOffsets`.
- User diameter scaling applies globally to all attached effect geometry; vacuum expansion supplies the template atmosphere controller; optional user color override is applied after original color curves. Neither UI adjustment rewrites the preserved original template.
- Nominal nozzle reference radii are derived at full throttle, atmosphere input 1 and experiment random midpoint: K13 0.7, K05/K06 0.55, M01/G01 0.5983, M03/H06 0.58, M06 0.772, H05 0.6, G05 0.636. One common block/source unit applies to all attached layers; this does not constrain the expanded tail diameter. K13's native -Y exhaust is normalized at whole-template level; other selected templates are authored along +Z.
- Resource partition: `src/main/resources/assets/text/waterfall/` and adapted runtime Waterfall renderer/shaders identified separately in the integration manifest.
- Offline converter: `tools/convert_waterfall.py`; validator: `tools/verify_waterfall_assets.py`. Decoder is a separately licensed GPL offline tool, not a Minecraft runtime dependency; see [decoder provenance](../../io_object_mu/ff042349/PROVENANCE.md).

## Controllers and fidelity boundary

Templates define modifier curves, but MODULE controllers belong to the engine that consumes each template. The installed WaterfallRestock RS-25 patch supplied factual Perlin parameters for `randomshock1..4`; the JSON records their originating path and source hash. No WaterfallRestock model, texture, full engine patch, or sound is copied into this mod.

No consuming MODULE for the newer `hydrolox-rs25-2` or `methalox-upper-2` was installed. Their absent controller definitions are explicitly experiment inputs, not falsely presented as recovered original engine behavior. The original Waterfall RandomnessController, atmosphere-density controller and ignition event controller sources are retained. Original atmosphere input is density raised to exponent 0.512; the experimental expansion slider directly supplies a normalized atmosphere-controller value rather than pretending Minecraft altitude is KSP density.

Missing random controller experiment ranges are recorded per template as the union of referenced curve input domains. This is an explicit adaptation, not a claim to recover the original uninstalled host MODULE. `source-material-baselines.json` independently evaluates source material/curve inputs at both atmosphere endpoints, so rendered and controller-zero effects can be distinguished when auditing runtime coverage. Invalid analytic-volume rays that produce nonpositive integration intervals or NaN/Infinity are discarded rather than letting GPU clamp turn invalid edge pixels into opaque white. Finite valid source colors and parameter ratios remain unchanged.

## License and distribution

- Waterfall declares CC BY-NC-SA 4.0 for its content except separately bundled dependencies. `upstream/LICENSE.md` and `upstream/README.md` are byte-exact canonical files from the pinned commit; no bundled ModuleManager code is included here.
- No differing file/asset-specific license was found for the selected templates, FX resources or shaders in the inspected release.
- Preserve Waterfall contributor attribution and original template credits; link https://creativecommons.org/licenses/by-nc-sa/4.0/; identify modifications; distribute this adapted partition under CC BY-NC-SA 4.0, with no commercial distribution or added restrictions.
- The text project's own independently authored engine block/UI code is not automatically relicensed by this record; adapted Waterfall material must not be represented as All Rights Reserved.
- Source/modified-source availability: original consumed material is under `upstream/`, adapted JSON/GLSL/Java is in the project source distribution. Integration must include notices and this evidence in the runtime JAR and ship corresponding adapted source.
- Exact target/source rows and destination hashes are in `files.csv`; raw snapshot hashes in `source-hashes.json`; conversion validation in `conversion-verification.json`.
- Build integration and runtime shader parity must be verified by the root task before claiming the complete port is finished. This record certifies converted asset/source evidence, not an unobserved visual parity test.
