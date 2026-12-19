// Filter only the two whole-body pose decisions in PlayerRenderer.setupRotations.
// Never mutate entity swim/flight state or suppress its limb animations.
function initializeCoreMod() {
    var ASMAPI = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
    var VarInsnNode = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    return {
        jetpackBodyPose: {
            target: {type: 'METHOD', class: 'net.minecraft.client.renderer.entity.player.PlayerRenderer',
                methodName: ASMAPI.mapMethod('m_7523_'),
                methodDesc: '(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V'},
            transformer: function(method) {
                var swim = null;
                var flying = null;
                for (var node = method.instructions.getFirst(); node != null; node = node.getNext()) {
                    if (node.getOpcode() != Opcodes.INVOKEVIRTUAL
                            || node.owner != 'net/minecraft/client/player/AbstractClientPlayer') continue;
                    if (node.name == ASMAPI.mapMethod('m_20998_') && node.desc == '(F)F') {
                        if (swim != null) throw new Error('Multiple swim pose reads in PlayerRenderer.setupRotations');
                        swim = node;
                    }
                    if (node.name == ASMAPI.mapMethod('m_21255_') && node.desc == '()Z') {
                        if (flying != null) throw new Error('Multiple flight pose reads in PlayerRenderer.setupRotations');
                        flying = node;
                    }
                }
                if (swim == null || flying == null) throw new Error('Missing body pose reads in PlayerRenderer.setupRotations');
                function filter(call, name, value) {
                    var hook = new InsnList();
                    hook.add(new VarInsnNode(Opcodes.ALOAD, 1));
                    hook.add(new VarInsnNode(Opcodes.ALOAD, 2));
                    hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, 'com/hbm/ntm/client/renderer/ModularJetpackRenderer',
                        name, '(' + value + 'Lnet/minecraft/world/entity/player/Player;Lcom/mojang/blaze3d/vertex/PoseStack;)' + value, false));
                    method.instructions.insert(call, hook);
                }
                filter(swim, 'swimForBodyRotation', 'F');
                filter(flying, 'fallFlyingForBodyRotation', 'Z');
                return method;
            }
        }
    };
}
