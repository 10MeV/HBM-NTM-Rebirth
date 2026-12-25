// Use accepted player movement before vanilla accumulates/settles fall distance.
function initializeCoreMod() {
    var ASMAPI = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
    var VarInsnNode = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    return {
        jetpackFallDistance: {
            target: {type: 'METHOD', class: 'net.minecraft.server.level.ServerPlayer',
                methodName: ASMAPI.mapMethod('m_289599_'), methodDesc: '(DDDZ)V'},
            transformer: function(method) {
                var hook = new InsnList();
                hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                hook.add(new VarInsnNode(Opcodes.DLOAD, 3));
                hook.add(new VarInsnNode(Opcodes.ILOAD, 7));
                hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, 'com/hbm/ntm/armor/jetpack/JetpackFlight',
                    'beforeCheckFallDamage', '(Lnet/minecraft/server/level/ServerPlayer;DZ)V', false));
                method.instructions.insert(hook);
                return method;
            }
        }
    };
}
