# NTM: Space source and asset attribution

This migration adapts the room flood-fill, provider/position query and dynamic
seal concepts from the user-supplied NTM: Space source tree:
`Hbm-s-Nuclear-Tech-GIT-space-travel-twopointfive`.

Upstream project (as linked in the supplied README): https://github.com/JameH2/Hbm-s-Nuclear-Tech-GIT
(space-travel-twopointfive branch; local source tree supplied for this migration).
Project links and author credits are retained in the upstream README; it credits
JamesH_2 and Mellow for the space fork and the original HBM contributors.

The upstream README declares GNU LGPL version 3 and includes `LICENSE` (GPLv3)
and `LICENSE.LESSER` (LGPLv3). The existing packaged `hbm-original/LICENSE` and
`hbm-original/LICENSE.LESSER` contain these standard license texts. This notice
does not change the combined Rebirth distribution's existing GPLv3 requirements.

Adapted source contracts: `handler/atmosphere/AtmosphereBlob`,
`ChunkAtmosphereHandler`, `ChunkAtmosphereManager`, `IAtmosphereProvider`,
`IBlockSealable`, `TileEntityAirPump`, `TileEntityAirScrubber`, and
`TileEntityMachineVacuumCircuit`. Modern room and cleanroom classes identify
their source contract in comments and the engineering trace. No original
`AdjacencyGraph` implementation is copied into the new room library.

Reused assets: `vent_chlorine_seal_top.png` and `vent_chlorine_seal_side.png`,
already present in this project from HBM. Both were verified byte-identical to
the specified space fork. They provide the original Air Vent appearance.

The Dyson suite also adapts `CBT_Dyson`, `MachineDysonLauncher`,
`MachineDysonReceiver`, `MachineDysonConverterHE/TU`, their tile entities and
renderers, `SatelliteDysonRelay`, `SkyProviderCelestial#renderSwarm`, the
`swarm.vert/frag` formulas, `ParticleGlow`, and the FATO overdrive dependency
from `BlockPlushie`. Reused assets include the four Dyson machine OBJ/PNG
pairs, the Teto OBJ and two textures, satellite/item textures, Dyson beam and
spinlauncher sounds, and the Teto sound. English and Chinese names and
descriptions retain the supplied source text. The modern shader and API
bridges are Rebirth modifications; planetary atmosphere conversion is omitted
at the user's request.
