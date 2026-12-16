// Only filter Player.hurtArmor's ordinary wear. Player.hurtHelmet and direct
// item damage are separate effects. The original Inventory call stays in place.
function initializeCoreMod() {
    var ASMAPI = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
    var VarInsnNode = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    return {
        deferHbmArmorWear: {
            target: {type: 'METHOD', class: 'net.minecraft.world.entity.player.Player',
                methodName: ASMAPI.mapMethod('m_6472_'),
                methodDesc: '(Lnet/minecraft/world/damagesource/DamageSource;F)V'},
            transformer: function(method) {
                var call = null;
                for (var node = method.instructions.getFirst(); node != null; node = node.getNext()) {
                    if (node.getOpcode() == Opcodes.INVOKEVIRTUAL
                            && node.owner == 'net/minecraft/world/entity/player/Inventory'
                            && node.name == ASMAPI.mapMethod('m_150072_')
                            && node.desc == '(Lnet/minecraft/world/damagesource/DamageSource;F[I)V') {
                        if (call != null) throw new Error('Multiple Inventory.hurtArmor calls in Player.hurtArmor');
                        call = node;
                    }
                }
                if (call == null) throw new Error('Missing Inventory.hurtArmor call in Player.hurtArmor');
                var hook = new InsnList();
                hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, 'com/hbm/ntm/damage/HbmArmorDamageCompatibility',
                    'vanillaWearSlots', '([ILnet/minecraft/world/entity/player/Player;)[I', false));
                method.instructions.insertBefore(call, hook);
                return method;
            }
        }
    };
}
