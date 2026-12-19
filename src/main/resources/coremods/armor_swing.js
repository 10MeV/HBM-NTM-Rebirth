// Both swing restart and progress use this private method. Keep the actual
// effect and every other caller of MobEffectUtil.getDigSpeedAmplification intact.
function initializeCoreMod() {
    var ASMAPI = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
    var VarInsnNode = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    return {
        armorSwingDuration: {
            target: {type: 'METHOD', class: 'net.minecraft.world.entity.LivingEntity',
                methodName: ASMAPI.mapMethod('m_21304_'), methodDesc: '()I'},
            transformer: function(method) {
                var call = null;
                for (var node = method.instructions.getFirst(); node != null; node = node.getNext()) {
                    if (node.getOpcode() == Opcodes.INVOKESTATIC
                            && node.owner == 'net/minecraft/world/effect/MobEffectUtil'
                            && node.name == ASMAPI.mapMethod('m_19586_')
                            && node.desc == '(Lnet/minecraft/world/entity/LivingEntity;)I') {
                        if (call != null) throw new Error('Multiple Haste reads in getCurrentSwingDuration');
                        call = node;
                    }
                }
                if (call == null) throw new Error('Missing Haste read in getCurrentSwingDuration');
                var hook = new InsnList();
                hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, 'com/hbm/ntm/player/HbmPlayerProperties',
                    'hasteForSwing', '(ILnet/minecraft/world/entity/LivingEntity;)I', false));
                method.instructions.insert(call, hook);
                return method;
            }
        }
    };
}
