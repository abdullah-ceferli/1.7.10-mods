package dev.industrialtechnology.energy.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Keep ordinary HBM spotlight callbacks active outside pending blueprint placements. */
public final class BlueprintSpotlightTransformer implements IClassTransformer, Opcodes {
    @Override public byte[] transform(String name, String transformedName, byte[] original) {
        if (original == null || !"com.hbm.blocks.machine.Spotlight".equals(transformedName)) return original;
        ClassNode type = new ClassNode();
        new ClassReader(original).accept(type, 0);
        boolean changed = false;
        for (Object candidate : type.methods) {
            MethodNode method = (MethodNode) candidate;
            if (!isLampCallback(method)) continue;
            LabelNode active = new LabelNode();
            InsnList defer = new InsnList();
            defer.add(new VarInsnNode(ALOAD, 1));
            for (int index = 2; index <= 4; index++) defer.add(new VarInsnNode(ILOAD, index));
            defer.add(new MethodInsnNode(INVOKESTATIC, "dev/industrialtechnology/blueprint/BlueprintLighting",
                    "isStaged", "(Ljava/lang/Object;III)Z", false));
            defer.add(new JumpInsnNode(IFEQ, active));
            defer.add(new InsnNode(RETURN));
            defer.add(active);
            defer.add(new FrameNode(F_SAME, 0, null, 0, null));
            method.instructions.insert(defer);
            changed = true;
        }
        if (!changed) return original;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        type.accept(writer);
        return writer.toByteArray();
    }

    private static boolean isLampCallback(MethodNode method) {
        if (!method.desc.startsWith("(Lnet/minecraft/world/World;III") || !method.desc.endsWith(")V")) return false;
        switch (method.name) {
            case "onBlockAdded": case "func_149726_b":
            case "onNeighborBlockChange": case "func_149695_a":
            case "updateTick": case "func_149674_a":
            case "breakBlock": case "func_149749_a":
                return true;
            default:
                return false;
        }
    }
}
