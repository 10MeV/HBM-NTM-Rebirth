package com.hbm.ntm.block;

/** Leaves share the source BlockLayering geometry and support contract. */
public class LegacyLeavesLayerBlock extends LegacyLayeringBlock {
    public LegacyLeavesLayerBlock(Properties properties) {
        super(properties, Kind.LEAVES);
    }
}
