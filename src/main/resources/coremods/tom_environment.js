// WorldProviderNTM used overridable 1.7.10 provider methods. Forge 1.20.1
// exposes no equivalent event for sky/star/cloud brightness or Level#isDay.
// Decorate only those return values; preserve vanilla and other mods' bodies.
function initializeCoreMod() {
    var ASMAPI = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
    var VarInsnNode = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var client = 'com/hbm/ntm/client/ClientTomImpactEnvironment';
    var vec = 'Lnet/minecraft/world/phys/Vec3;';
    var level = 'Lnet/minecraft/client/multiplayer/ClientLevel;';
    var effects = 'Lnet/minecraft/client/renderer/DimensionSpecialEffects;';
    function filter(className, methodName, descriptor, opcode, owner, helper, helperDescriptor) {
        return {
            target: { type: 'METHOD', class: className, methodName: ASMAPI.mapMethod(methodName), methodDesc: descriptor },
            transformer: function(method) {
                var count = 0;
                var nodes = method.instructions.toArray();
                for (var i = 0; i < nodes.length; i++) {
                    if (nodes[i].getOpcode() === opcode) {
                        var call = new InsnList();
                        call.add(new VarInsnNode(Opcodes.ALOAD, 0));
                        call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, owner, helper, helperDescriptor, false));
                        method.instructions.insertBefore(nodes[i], call);
                        count++;
                    }
                }
                if (count === 0) throw new Error('Missing TOM environment return: ' + className + '.' + methodName);
                return method;
            }
        };
    }
    return {
        tomDay: filter('net.minecraft.world.level.Level', 'm_46461_', '()Z', Opcodes.IRETURN,
            'com/hbm/ntm/world/TomImpactEnvironment', 'isDay', '(ZLnet/minecraft/world/level/Level;)Z'),
        tomSky: filter('net.minecraft.client.multiplayer.ClientLevel', 'm_171660_', '(' + vec + 'F)' + vec,
            Opcodes.ARETURN, client, 'sky', '(' + vec + level + ')' + vec),
        tomClouds: filter('net.minecraft.client.multiplayer.ClientLevel', 'm_104808_', '(F)' + vec,
            Opcodes.ARETURN, client, 'clouds', '(' + vec + level + ')' + vec),
        tomStars: filter('net.minecraft.client.multiplayer.ClientLevel', 'm_104811_', '(F)F',
            Opcodes.FRETURN, client, 'brightness', '(F' + level + ')F'),
        tomSun: filter('net.minecraft.client.multiplayer.ClientLevel', 'm_104805_', '(F)F',
            Opcodes.FRETURN, client, 'brightness', '(F' + level + ')F'),
        tomSunrise: filter('net.minecraft.client.renderer.DimensionSpecialEffects', 'm_7518_', '(FF)[F',
            Opcodes.ARETURN, client, 'sunrise', '([F' + effects + ')[F'),
        tomFog: filter('net.minecraft.client.renderer.DimensionSpecialEffects$OverworldEffects', 'm_5927_', '(' + vec + 'F)' + vec,
            Opcodes.ARETURN, client, 'fog', '(' + vec + effects + ')' + vec)
    };
}
