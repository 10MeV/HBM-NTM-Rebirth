package com.hbm.ntm.client.anim;

import com.hbm.ntm.blockentity.GenericDoorBlockEntity;
import com.hbm.ntm.client.anim.LegacyBusAnimationKeyframe.IType;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** DoorDecl's source bus declarations, evaluated by the existing shared animation library. */
public final class LegacyDoorAnimationPlans {
    private static final Map<String, LegacyBusAnimation> PLANS = new ConcurrentHashMap<>();
    private LegacyDoorAnimationPlans() { }

    public static double sample(String id, byte state, int elapsedMillis, String bus, int dimension) {
        LegacyBusAnimation animation = PLANS.computeIfAbsent(id + ":" + state, ignored -> switch (id) {
            case "vault_door" -> vault_door(state);
            case "sliding_blast_door" -> slide_door(state);
            case "water_door" -> water_door(state);
            case "cargo_door" -> cargo_door(state);
            default -> throw new IllegalArgumentException("No specialized door bus: " + id);
        });
        if (animation == null) return state == GenericDoorBlockEntity.STATE_OPEN ? 1.0D : 0.0D;
        double[] transform = animation.getTimedTransformation(bus, Math.max(0, elapsedMillis));
        return transform == null ? 0.0D : transform[dimension];
    }

    private static LegacyBusAnimation vault_door(byte state) {
			if(state == GenericDoorBlockEntity.STATE_OPENING) return new LegacyBusAnimation()
					.addBus("PULL", new LegacyBusAnimationSequence().setPos(0, 0, 0).addPos(0, 0, 1, 2_000, IType.SIN_FULL))
					.addBus("SLIDE", new LegacyBusAnimationSequence().addPos(0, 0, 0, 2000).addPos(1, 0, 0, 4_000));
			if(state == GenericDoorBlockEntity.STATE_CLOSING) return new LegacyBusAnimation()
					.addBus("PULL", new LegacyBusAnimationSequence().setPos(0, 0, 1).addPos(0, 0, 1, 4_000).addPos(0, 0, 0, 2_000, IType.SIN_FULL))
					.addBus("SLIDE", new LegacyBusAnimationSequence().setPos(1, 0, 0).addPos(0, 0, 0, 4_000));
			return null;
		    }
    private static LegacyBusAnimation slide_door(byte state) {
			if(state == GenericDoorBlockEntity.STATE_OPENING) return new LegacyBusAnimation()
					.addBus("LOCK", new LegacyBusAnimationSequence().setPos(0, 0, 0).addPos(1, 0, 0, 200))
					.addBus("DOOR", new LegacyBusAnimationSequence().setPos(0, 0, 0).addPos(0, 0, 0, 350).addPos(0, 0.05, 0, 200).addPos(0, 1, 0, 650, IType.SIN_UP));
			if(state == GenericDoorBlockEntity.STATE_CLOSING) return new LegacyBusAnimation()
					.addBus("LOCK", new LegacyBusAnimationSequence().setPos(1, 0, 0).addPos(1, 0, 0, 1000).addPos(0, 0, 0, 200))
					.addBus("DOOR", new LegacyBusAnimationSequence().setPos(0, 1, 0).addPos(0, 0.05, 0, 650, IType.SIN_UP).addPos(0, 0, 0, 200));
			return null;
		    }
    private static LegacyBusAnimation water_door(byte state) {
			if(state == GenericDoorBlockEntity.STATE_OPENING) return new LegacyBusAnimation()
					.addBus("DOOR", new LegacyBusAnimationSequence().setPos(0, 0, 0).addPos(0, 0, 0, 1500).addPos(0, 1, 0, 1500, IType.SIN_FULL))
					.addBus("BOLT", new LegacyBusAnimationSequence().setPos(0, 0, 0).addPos(0, 0, 1, 1500, IType.SIN_FULL));
			if(state == GenericDoorBlockEntity.STATE_CLOSING) return new LegacyBusAnimation()
					.addBus("DOOR", new LegacyBusAnimationSequence().setPos(0, 1, 0).addPos(0, 0, 0, 1500, IType.SIN_FULL))
					.addBus("BOLT", new LegacyBusAnimationSequence().setPos(0, 0, 1).addPos(0, 0, 1, 1200).addPos(0, 0, 0, 1500, IType.SIN_FULL));
			return null;
		    }
    private static LegacyBusAnimation cargo_door(byte state) {
			int half = 60 * 25;
			if(state == GenericDoorBlockEntity.STATE_OPENING) return new LegacyBusAnimation()
				.addBus("BOT", new LegacyBusAnimationSequence().setPos(0, 0, 0).addPos(0, 1, 0, half * 2))
				.addBus("TOP", new LegacyBusAnimationSequence().setPos(0, 0, 0).addPos(0, 0, 0, half).addPos(0, 1, 0, half));
			if(state == GenericDoorBlockEntity.STATE_CLOSING) return new LegacyBusAnimation()
				.addBus("BOT", new LegacyBusAnimationSequence().setPos(0, 1, 0).addPos(0, 0, 0, half * 2))
				.addBus("TOP", new LegacyBusAnimationSequence().setPos(0, 1, 0).addPos(0, 1, 0, half).addPos(0, 0, 0, half));
			return null;
		    }
}
