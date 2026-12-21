package com.eloader.agent;

import com.eloader.hook.HookRegistry;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.Map;

public final class HookTransformer implements ClassFileTransformer {
    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (className == null) return null;
        String dot = className.replace('/', '.');
        Map<String, HookRegistry.MethodHooks> hooks = HookRegistry.forClass(dot);
        if (hooks == null || hooks.isEmpty()) return null;
        try {
            ClassReader cr = new ClassReader(classfileBuffer);
            ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_MAXS);
            cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    MethodVisitor mv = super.visitMethod(access, name, descriptor, signature, exceptions);
                    HookRegistry.MethodHooks mh = hooks.get(name);
                    if (mh == null || (mh.head.isEmpty() && mh.tail.isEmpty())) return mv;
                    if ((access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) return mv;
                    if (name.equals("<init>") || name.equals("<clinit>")) {
                        System.out.println("[E-Loader] 构造器和静态初始化块不支持挂钩子，跳过 " + dot + "#" + name);
                        return mv;
                    }
                    boolean isStatic = (access & Opcodes.ACC_STATIC) != 0;
                    boolean hasHead = !mh.head.isEmpty();
                    boolean hasTail = !mh.tail.isEmpty();
                    return new MethodVisitor(Opcodes.ASM9, mv) {
                        @Override
                        public void visitCode() {
                            super.visitCode();
                            if (hasHead) emit(dot, name, "head", isStatic);
                        }

                        @Override
                        public void visitInsn(int opcode) {
                            if (hasTail && opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN) {
                                emit(dot, name, "tail", isStatic);
                            }
                            super.visitInsn(opcode);
                        }

                        private void emit(String cls, String method, String point, boolean stat) {
                            mv.visitLdcInsn(HookRegistry.key(cls, method, point));
                            if (!stat) mv.visitVarInsn(Opcodes.ALOAD, 0);
                            mv.visitMethodInsn(Opcodes.INVOKESTATIC, "com/eloader/hook/ELoaderHookRuntime", "dispatch",
                                    stat ? "(Ljava/lang/String;)V" : "(Ljava/lang/String;Ljava/lang/Object;)V", false);
                        }
                    };
                }
            }, 0);
            System.out.println("[E-Loader] 已改写类 " + dot + "，塞进去了 " + hooks.size() + " 个方法的钩子");
            return cw.toByteArray();
        } catch (Throwable t) {
            System.out.println("[E-Loader] 改写类失败 " + dot + ": " + t);
            t.printStackTrace(System.out);
            return null;
        }
    }
}
