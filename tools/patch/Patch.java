import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import java.nio.file.*;

/** java Patch <epm handler class> <parcool FastRun class>  : edits both class files in place */
public class Patch implements Opcodes {
    static final String HOOK = "dev/spake404/epm/shooterpatch/TacHook";

    public static void main(String[] a) throws Exception {
        edit(a[0], m -> {
            if (m.name.equals("chooseFastRunAnimation")) {
                InsnList l = new InsnList();
                l.add(new VarInsnNode(ALOAD, 0));
                l.add(new MethodInsnNode(INVOKESTATIC, HOOK, "apply", "(Ljava/lang/Object;)V", false));
                m.instructions.insert(l);
                return true;
            }
            if (m.name.equals("triggerNaturalSprinterDashOnFastRunStart")) {   // no dash from our sprint
                LabelNode go = new LabelNode();
                InsnList l = new InsnList();
                l.add(new MethodInsnNode(INVOKESTATIC, HOOK, "active", "()Z", false));
                l.add(new JumpInsnNode(IFEQ, go));
                l.add(new InsnNode(RETURN));
                l.add(go);
                l.add(new FrameNode(F_SAME, 0, null, 0, null));
                m.instructions.insert(l);
                return true;
            }
            return false;
        }, 2);
        if (a.length > 2) edit(a[2], m -> {                                    // CodArmor: first person only
            if (!m.name.equals("onRenderPlayerPre") && !m.name.equals("onRenderPlayerPost")
                    && !m.name.equals("onCameraAngles") && !m.name.equals("onComputeFov")) return false;
            LabelNode go = new LabelNode();
            InsnList l = new InsnList();
            l.add(new VarInsnNode(ALOAD, 0));
            l.add(new MethodInsnNode(INVOKESTATIC, "com/example/codarmormod/shooterpatch/CodGuard", "skip", "(Ljava/lang/Object;)Z", false));
            l.add(new JumpInsnNode(IFEQ, go));
            l.add(new InsnNode(RETURN));
            l.add(go);
            l.add(new FrameNode(F_SAME, 0, null, 0, null));
            m.instructions.insert(l);
            return true;
        }, 4);
        if (a.length > 3) edit(a[3], m -> {                                    // CodArmor: our controller starts the sprint
            if (!m.name.equals("tickTacSprint")) return false;
            boolean hit = false;
            for (AbstractInsnNode n : m.instructions.toArray())
                if (n instanceof MethodInsnNode mi && mi.getOpcode() == INVOKESTATIC && mi.name.equals("startTacSprint")) {
                    m.instructions.set(n, new InsnNode(POP));          // drops the LocalPlayer argument, no call
                    hit = true;
                }
            return hit;
        }, 1);
        if (a.length > 4) edit(a[4], m -> {                                    // TaCZ Rooms: no automatic attachments
            if (!m.name.equals("apply") && !m.name.equals("applyNow") && !m.name.equals("applyPresetTo")) return false;
            boolean isVoid = m.desc.endsWith(")V");
            LabelNode go = new LabelNode();
            InsnList l = new InsnList();
            l.add(new MethodInsnNode(INVOKESTATIC, "com/taczrooms/server/AttachGate", "allowed", "()Z", false));
            l.add(new JumpInsnNode(IFNE, go));
            if (isVoid) l.add(new InsnNode(RETURN)); else { l.add(new InsnNode(ICONST_0)); l.add(new InsnNode(IRETURN)); }
            l.add(go);
            l.add(new FrameNode(F_SAME, 0, null, 0, null));
            m.instructions.insert(l);
            return true;
        }, 3);
        if (a.length > 6) {
            edit(a[5], m -> {                                                  // TaCZ LeftHandRender.render: freed left hand
                if (!m.name.equals("render") || !m.desc.endsWith(")V")) return false;
                LabelNode go = new LabelNode();
                InsnList l = new InsnList();
                l.add(new MethodInsnNode(INVOKESTATIC, "com/tacz/guns/client/shooterhook/Hook", "leftHandFree", "()Z", false));
                l.add(new JumpInsnNode(IFEQ, go));
                l.add(new InsnNode(RETURN));
                l.add(go);
                l.add(new FrameNode(F_SAME, 0, null, 0, null));
                m.instructions.insert(l);
                return true;
            }, 1);
            edit(a[6], m -> {                                                  // TaCZ run animation: not "sprinting" in a tactical sprint
                if (!m.name.equals("lambda$tickAnimation$0")) return false;
                boolean hit = false;
                for (AbstractInsnNode n : m.instructions.toArray())
                    if (n instanceof MethodInsnNode mi && mi.getOpcode() == INVOKEVIRTUAL && mi.name.equals("m_20142_")) {
                        m.instructions.set(n, new MethodInsnNode(INVOKESTATIC, "com/tacz/guns/client/shooterhook/Hook", "sprinting", "(Ljava/lang/Object;)Z", false));
                        hit = true;
                    }
                return hit;
            }, 1);
        }
        edit(a[1], m -> {                                                      // fast run can never start or continue
            if (!m.name.equals("canStart") && !m.name.equals("canContinue")) return false;
            if (!m.desc.endsWith(")Z") || (m.access & ACC_BRIDGE) != 0) return false;
            LabelNode never = new LabelNode();
            InsnList l = new InsnList();
            l.add(new InsnNode(ICONST_1));
            l.add(new JumpInsnNode(IFEQ, never));
            l.add(new InsnNode(ICONST_0));
            l.add(new InsnNode(IRETURN));
            l.add(never);
            l.add(new FrameNode(F_SAME, 0, null, 0, null));
            m.instructions.insert(l);
            return true;
        }, 2);
    }

    interface Edit { boolean apply(MethodNode m); }

    static void edit(String file, Edit e, int expected) throws Exception {
        ClassNode node = new ClassNode();
        new ClassReader(Files.readAllBytes(Path.of(file))).accept(node, 0);
        int done = 0;
        for (MethodNode m : node.methods) if (e.apply(m)) done++;
        if (done != expected) throw new IllegalStateException(file + ": patched " + done + " of " + expected);
        ClassWriter w = new ClassWriter(0);
        node.accept(w);
        Files.write(Path.of(file), w.toByteArray());
    }
}
