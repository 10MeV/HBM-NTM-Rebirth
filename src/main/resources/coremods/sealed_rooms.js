// Invalidate before native chunk mutation, including commands, pistons,
// machines and custom explosions; never infer safety from player-only events.
function initializeCoreMod() {
    var ASMAPI = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
    var VarInsnNode = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    return {
        roomBlockChange: {
            target: {type: 'METHOD', class: 'net.minecraft.world.level.chunk.LevelChunk',
                methodName: ASMAPI.mapMethod('m_6978_'),
                methodDesc: '(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;'},
            transformer: function(method) {
                var hook = new InsnList();
                hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                hook.add(new VarInsnNode(Opcodes.ALOAD, 1));
                hook.add(new VarInsnNode(Opcodes.ALOAD, 2));
                hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, 'com/hbm/ntm/room/SealedRoomManager',
                    'blockChanging', '(Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V', false));
                method.instructions.insert(hook);
                return method;
            }
        }
    };
}
