// SPDX-License-Identifier: MPL-2.0

package sacboot;

import static org.objectweb.asm.Opcodes.*;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public final class Transformer implements IClassTransformer {
    public byte[] transform(String name, String transformed, byte[] bytes) {
        if (bytes == null) return null;
        boolean game =
                "net.minecraft.client.Minecraft".equals(transformed) || "bib".equals(transformed);
        boolean options =
                "net.minecraft.client.settings.GameSettings".equals(transformed)
                        || "bid".equals(transformed);
        boolean chat =
                "net.minecraft.client.gui.GuiChat".equals(transformed) || "bkn".equals(transformed);
        boolean completer =
                "net.minecraft.util.TabCompleter".equals(transformed) || "blq".equals(transformed);
        if (!options && !game && !chat && !completer) return bytes;
        ClassNode c = new ClassNode();
        new ClassReader(bytes).accept(c, 0);
        boolean raw = c.name.equals("bib") || c.name.equals("bkn") || c.name.equals("blq");
        for (Object obj : c.methods) {
            MethodNode m = (MethodNode) obj;
            if (options
                    && m.desc.equals("()V")
                    && m.name.equals(c.name.equals("bid") ? "a" : "func_74300_a")) {
                InsnList keys = new InsnList();
                keys.add(new VarInsnNode(ALOAD, 0));
                keys.add(new LdcInsnNode(c.name.equals("bid") ? "as" : "field_74324_K"));
                keys.add(new IntInsnNode(BIPUSH, 29));
                keys.add(
                        new MethodInsnNode(
                                INVOKESTATIC,
                                "sac/Binding",
                                "install",
                                "(Ljava/lang/Object;Ljava/lang/String;I)V",
                                false));
                m.instructions.insert(keys);
            }
            if (game && m.name.equals(raw ? "az" : "func_71411_J") && m.desc.equals("()V")) {
                InsnList hook = new InsnList();
                hook.add(new VarInsnNode(ALOAD, 0));
                hook.add(
                        new MethodInsnNode(
                                INVOKESTATIC,
                                "sac/Client",
                                "frame",
                                "(Ljava/lang/Object;)V",
                                false));
                m.instructions.insert(hook);
            }

            if (chat && m.name.equals(raw ? "a" : "func_73869_a") && m.desc.equals("(CI)V")) {
                InsnList hook = new InsnList();
                hook.add(new VarInsnNode(ALOAD, 0));
                hook.add(new VarInsnNode(ILOAD, 2));
                hook.add(
                        new MethodInsnNode(
                                INVOKESTATIC,
                                "sac/Legacy",
                                "key",
                                "(Ljava/lang/Object;I)Z",
                                false));
                returnIfHandled(m, hook);
            }
            if ((chat
                            && m.name.equals("func_146405_a")
                            && m.desc.equals("(Ljava/lang/String;Ljava/lang/String;)V"))
                    || (completer
                            && m.name.equals(raw ? "a" : "func_186838_a")
                            && m.desc.equals("(Ljava/lang/String;)V"))) {
                String list = chat ? "field_146412_t" : raw ? "f" : "field_186849_f";
                InsnList hook = new InsnList();
                hook.add(new VarInsnNode(ALOAD, 0));
                hook.add(new VarInsnNode(ALOAD, 1));
                hook.add(new VarInsnNode(ALOAD, 0));
                hook.add(new FieldInsnNode(GETFIELD, c.name, list, "Ljava/util/List;"));
                hook.add(
                        new MethodInsnNode(
                                INVOKESTATIC,
                                "sac/Legacy",
                                "suggest",
                                "(Ljava/lang/Object;Ljava/lang/String;Ljava/util/List;)Z",
                                false));
                returnIfHandled(m, hook);
            }
            if (chat
                    && m.desc.equals("([Ljava/lang/String;)V")
                    && (m.name.equals("func_146406_a")
                            || m.name.equals(raw ? "a" : "func_184072_a"))) {
                InsnList hook = new InsnList();
                hook.add(new VarInsnNode(ALOAD, 0));
                hook.add(new VarInsnNode(ALOAD, 1));
                hook.add(
                        new MethodInsnNode(
                                INVOKESTATIC,
                                "sac/Legacy",
                                "roots",
                                "(Ljava/lang/Object;[Ljava/lang/String;)[Ljava/lang/String;",
                                false));
                hook.add(new VarInsnNode(ASTORE, 1));
                m.instructions.insert(hook);
            }
            if (!game) continue;
            // Only redirect the vanilla pair saveScreenshot -> printChatMessage.
            for (AbstractInsnNode ins : m.instructions.toArray()) {
                if (!(ins instanceof MethodInsnNode) || !(ins.getNext() instanceof MethodInsnNode))
                    continue;
                MethodInsnNode save = (MethodInsnNode) ins, print = (MethodInsnNode) ins.getNext();
                if (save.getOpcode() != INVOKESTATIC
                        || !save.owner.equals(raw ? "bif" : "net/minecraft/util/ScreenShotHelper")
                        || !save.desc.startsWith("(Ljava/io/File;IIL")
                        || print.getOpcode() != INVOKEVIRTUAL
                        || !print.name.equals(raw ? "a" : "func_146227_a")
                        || !print.owner.equals(raw ? "bjb" : "net/minecraft/client/gui/GuiNewChat"))
                    continue;
                m.instructions.remove(print);
                m.instructions.set(
                        save,
                        new MethodInsnNode(
                                INVOKESTATIC,
                                "sac/Legacy",
                                "grab",
                                "(Ljava/lang/Object;Ljava/io/File;IILjava/lang/Object;)V",
                                false));
            }
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        c.accept(writer);
        return writer.toByteArray();
    }

    private static void returnIfHandled(MethodNode method, InsnList hook) {
        LabelNode next = new LabelNode();
        hook.add(new JumpInsnNode(IFEQ, next));
        hook.add(new InsnNode(RETURN));
        hook.add(next);
        hook.add(new FrameNode(F_SAME, 0, null, 0, null));
        method.instructions.insert(hook);
    }
}
