// Only filter Player.hurtArmor's ordinary wear. Module recovery also covers
// helmet damage and direct wear, without changing any durability decisions.
function initializeCoreMod() {
    var ASMAPI = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
    var VarInsnNode = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    return {
        recoverBrokenArmorMods: {
            target: {type: 'METHOD', class: 'net.minecraft.world.item.ItemStack',
                methodName: ASMAPI.mapMethod('m_41622_'),
                methodDesc: '(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V'},
            transformer: function(method) {
                // After Forge damageItem, Unbreaking and the break callback, the
                // stack still identifies its armor item until shrink(1).
                var shrink = null;
                for (var node = method.instructions.getFirst(); node != null; node = node.getNext()) {
                    if (node.getOpcode() == Opcodes.INVOKEVIRTUAL
                            && node.owner == 'net/minecraft/world/item/ItemStack'
                            && node.name == ASMAPI.mapMethod('m_41774_') && node.desc == '(I)V') {
                        if (shrink != null) throw new Error('Multiple shrink calls in ItemStack.hurtAndBreak');
                        shrink = node;
                    }
                }
                if (shrink == null) throw new Error('Missing shrink call in ItemStack.hurtAndBreak');
                var hook = new InsnList();
                hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                hook.add(new VarInsnNode(Opcodes.ALOAD, 2));
                hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, 'com/hbm/ntm/armor/ArmorModHandler',
                    'returnModsOnBreak', '(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)V', false));
                method.instructions.insertBefore(shrink, hook);
                return method;
            }
        },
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
