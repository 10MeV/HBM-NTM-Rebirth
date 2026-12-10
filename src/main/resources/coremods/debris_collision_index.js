// Preserve native movement/collision callbacks; index out exact non-solid debris
// only during reactor debris EntityGetter#getEntityCollisions broad-phase queries.
function initializeCoreMod() {
    var ASMAPI = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var original = 'net/minecraft/util/ClassInstanceMultiMap';
    var indexed = 'com/hbm/ntm/util/HbmCollisionClassInstanceMultiMap';
    var query = '(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;';
    return {
        sectionStorage: {
            target: {type: 'METHOD', class: 'net.minecraft.world.level.entity.EntitySection', methodName: '<init>', methodDesc: '(Ljava/lang/Class;Lnet/minecraft/world/level/entity/Visibility;)V'},
            transformer: function(method) {
                var nodes = method.instructions.toArray();
                var count = 0;
                for (var i = 0; i < nodes.length; i++) {
                    var node = nodes[i];
                    if (node.getOpcode() === Opcodes.NEW && node.desc === original) {node.desc = indexed; count++;}
                    if (node.getOpcode() === Opcodes.INVOKESPECIAL && node.owner === original && node.name === '<init>' && node.desc === '(Ljava/lang/Class;)V') {node.owner = indexed; count++;}
                }
                if (count !== 2) throw new Error('Expected one native EntitySection storage construction, found ' + count);
                return method;
            }
        },
        collisionQuery: {
            target: {type: 'METHOD', class: 'net.minecraft.world.level.EntityGetter', methodName: ASMAPI.mapMethod('m_183134_'), methodDesc: '(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;'},
            transformer: function(method) {
                var nodes = method.instructions.toArray();
                var count = 0;
                for (var i = 0; i < nodes.length; i++) {
                    var node = nodes[i];
                    if (node.getOpcode() === Opcodes.INVOKEINTERFACE && node.owner === 'net/minecraft/world/level/EntityGetter' && node.name === ASMAPI.mapMethod('m_6249_') && node.desc === query) {
                        node.setOpcode(Opcodes.INVOKESTATIC);
                        node.owner = 'com/hbm/ntm/util/HbmDebrisCollisionQuery';
                        node.name = 'getEntities';
                        node.desc = '(Lnet/minecraft/world/level/EntityGetter;' + query.substring(1);
                        node.itf = false;
                        count++;
                    }
                }
                if (count !== 1) throw new Error('Expected one native EntityGetter collision query, found ' + count);
                return method;
            }
        }
    };
}
