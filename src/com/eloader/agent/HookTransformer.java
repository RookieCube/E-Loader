package com.eloader.agent;

import com.eloader.hook.HookRegistry;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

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
            ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_FRAMES) {
                @Override
                protected String getCommonSuperClass(String type1, String type2) {
                    ClassLoader cl = loader != null ? loader : HookTransformer.class.getClassLoader();
                    try {
                        Class<?> c = Class.forName(type1.replace('/', '.'), false, cl);
                        Class<?> d = Class.forName(type2.replace('/', '.'), false, cl);
                        if (c.isAssignableFrom(d)) return type1;
                        if (d.isAssignableFrom(c)) return type2;
                        if (c.isInterface() || d.isInterface()) return "java/lang/Object";
                        do {
                            c = c.getSuperclass();
                        } while (c != null && !c.isAssignableFrom(d));
                        return c == null ? "java/lang/Object" : c.getName().replace('.', '/');
                    } catch (Throwable t) {
                        return "java/lang/Object";
                    }
                }
            };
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
                    return new HookMethodVisitor(mv, dot, name, descriptor, isStatic, !mh.head.isEmpty(), !mh.tail.isEmpty());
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

    static final class HookMethodVisitor extends MethodVisitor {
        private final MethodVisitor out;
        private final String ownerClass;
        private final String methodName;
        private final boolean isStatic;
        private final boolean hasHead;
        private final boolean hasTail;
        private final Type[] argTypes;
        private final Type retType;
        private final int[] argSlots;
        private final int arraySlot;
        private final int headResultSlot;
        private final int retTempSlot;

        HookMethodVisitor(MethodVisitor mv, String ownerClass, String methodName, String descriptor,
                          boolean isStatic, boolean hasHead, boolean hasTail) {
            super(Opcodes.ASM9, mv);
            this.out = mv;
            this.ownerClass = ownerClass;
            this.methodName = methodName;
            this.isStatic = isStatic;
            this.hasHead = hasHead;
            this.hasTail = hasTail;
            this.argTypes = Type.getArgumentTypes(descriptor);
            this.retType = Type.getReturnType(descriptor);
            this.argSlots = new int[argTypes.length];
            int slot = isStatic ? 0 : 1;
            for (int i = 0; i < argTypes.length; i++) {
                argSlots[i] = slot;
                slot += argTypes[i].getSize();
            }
            this.arraySlot = slot;
            this.headResultSlot = slot + 1;
            this.retTempSlot = slot + 2;
        }

        @Override
        public void visitCode() {
            super.visitCode();
            if (hasHead) emitHead();
        }

        @Override
        public void visitInsn(int opcode) {
            if (hasTail && opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN) emitTail();
            super.visitInsn(opcode);
        }

        private void emitHead() {
            out.visitLdcInsn(HookRegistry.key(ownerClass, methodName, "head"));
            loadHost();
            buildArgsArray();
            out.visitInsn(Opcodes.DUP);
            out.visitVarInsn(Opcodes.ASTORE, arraySlot);
            emitDefaultValue(retType);
            out.visitMethodInsn(Opcodes.INVOKESTATIC, "com/eloader/hook/ELoaderHookRuntime", "dispatchHead",
                    "(Ljava/lang/String;Ljava/lang/Object;[Ljava/lang/Object;Ljava/lang/Object;)Lcom/eloader/hook/ELoaderHookRuntime$HeadResult;", false);
            out.visitVarInsn(Opcodes.ASTORE, headResultSlot);
            Label notCancelled = new Label();
            out.visitVarInsn(Opcodes.ALOAD, headResultSlot);
            out.visitJumpInsn(Opcodes.IFNULL, notCancelled);
            out.visitVarInsn(Opcodes.ALOAD, headResultSlot);
            out.visitMethodInsn(Opcodes.INVOKESTATIC, "com/eloader/hook/ELoaderHookRuntime", "headResultValue",
                    "(Lcom/eloader/hook/ELoaderHookRuntime$HeadResult;)Ljava/lang/Object;", false);
            if (retType.getSort() == Type.VOID) {
                out.visitInsn(Opcodes.POP);
            } else {
                unboxTo(retType);
            }
            out.visitInsn(returnOpcode(retType));
            out.visitLabel(notCancelled);
            for (int i = 0; i < argTypes.length; i++) {
                out.visitVarInsn(Opcodes.ALOAD, arraySlot);
                pushInt(i);
                out.visitInsn(Opcodes.AALOAD);
                unboxTo(argTypes[i]);
                out.visitVarInsn(storeOpcode(argTypes[i]), argSlots[i]);
            }
        }

        private void emitTail() {
            if (retType.getSort() == Type.VOID) {
                out.visitLdcInsn(HookRegistry.key(ownerClass, methodName, "tail"));
                loadHost();
                buildArgsArray();
                out.visitInsn(Opcodes.ACONST_NULL);
                out.visitMethodInsn(Opcodes.INVOKESTATIC, "com/eloader/hook/ELoaderHookRuntime", "dispatchTail",
                        "(Ljava/lang/String;Ljava/lang/Object;[Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", false);
                out.visitInsn(Opcodes.POP);
            } else {
                out.visitVarInsn(storeOpcode(retType), retTempSlot);
                out.visitLdcInsn(HookRegistry.key(ownerClass, methodName, "tail"));
                loadHost();
                buildArgsArray();
                out.visitVarInsn(loadOpcode(retType), retTempSlot);
                box(retType);
                out.visitMethodInsn(Opcodes.INVOKESTATIC, "com/eloader/hook/ELoaderHookRuntime", "dispatchTail",
                        "(Ljava/lang/String;Ljava/lang/Object;[Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", false);
                unboxTo(retType);
            }
        }

        private void emitDefaultValue(Type t) {
            switch (t.getSort()) {
                case Type.BOOLEAN: case Type.BYTE: case Type.SHORT: case Type.CHAR: case Type.INT:
                    out.visitInsn(Opcodes.ICONST_0); box(t); break;
                case Type.LONG: out.visitInsn(Opcodes.LCONST_0); box(t); break;
                case Type.FLOAT: out.visitInsn(Opcodes.FCONST_0); box(t); break;
                case Type.DOUBLE: out.visitInsn(Opcodes.DCONST_0); box(t); break;
                default: out.visitInsn(Opcodes.ACONST_NULL); break;
            }
        }

        private static int returnOpcode(Type t) {
            switch (t.getSort()) {
                case Type.VOID: return Opcodes.RETURN;
                case Type.BOOLEAN: case Type.BYTE: case Type.SHORT: case Type.CHAR: case Type.INT: return Opcodes.IRETURN;
                case Type.LONG: return Opcodes.LRETURN;
                case Type.FLOAT: return Opcodes.FRETURN;
                case Type.DOUBLE: return Opcodes.DRETURN;
                default: return Opcodes.ARETURN;
            }
        }

        private void loadHost() {
            if (isStatic) out.visitInsn(Opcodes.ACONST_NULL);
            else out.visitVarInsn(Opcodes.ALOAD, 0);
        }

        private void buildArgsArray() {
            pushInt(argTypes.length);
            out.visitTypeInsn(Opcodes.ANEWARRAY, "java/lang/Object");
            for (int i = 0; i < argTypes.length; i++) {
                out.visitInsn(Opcodes.DUP);
                pushInt(i);
                out.visitVarInsn(loadOpcode(argTypes[i]), argSlots[i]);
                box(argTypes[i]);
                out.visitInsn(Opcodes.AASTORE);
            }
        }

        private void pushInt(int v) {
            if (v >= -1 && v <= 5) {
                out.visitInsn(Opcodes.ICONST_0 + v);
            } else if (v >= Byte.MIN_VALUE && v <= Byte.MAX_VALUE) {
                out.visitIntInsn(Opcodes.BIPUSH, v);
            } else if (v >= Short.MIN_VALUE && v <= Short.MAX_VALUE) {
                out.visitIntInsn(Opcodes.SIPUSH, v);
            } else {
                out.visitLdcInsn(v);
            }
        }

        private void box(Type t) {
            switch (t.getSort()) {
                case Type.BOOLEAN: out.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Boolean", "valueOf", "(Z)Ljava/lang/Boolean;", false); break;
                case Type.BYTE: out.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Byte", "valueOf", "(B)Ljava/lang/Byte;", false); break;
                case Type.SHORT: out.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Short", "valueOf", "(S)Ljava/lang/Short;", false); break;
                case Type.CHAR: out.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Character", "valueOf", "(C)Ljava/lang/Character;", false); break;
                case Type.INT: out.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", false); break;
                case Type.LONG: out.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Long", "valueOf", "(J)Ljava/lang/Long;", false); break;
                case Type.FLOAT: out.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Float", "valueOf", "(F)Ljava/lang/Float;", false); break;
                case Type.DOUBLE: out.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Double", "valueOf", "(D)Ljava/lang/Double;", false); break;
                default: break;
            }
        }

        private void unboxTo(Type t) {
            switch (t.getSort()) {
                case Type.BOOLEAN: out.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Boolean"); out.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Boolean", "booleanValue", "()Z", false); break;
                case Type.BYTE: out.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Byte"); out.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Byte", "byteValue", "()B", false); break;
                case Type.SHORT: out.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Short"); out.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Short", "shortValue", "()S", false); break;
                case Type.CHAR: out.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Character"); out.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Character", "charValue", "()C", false); break;
                case Type.INT: out.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Integer"); out.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Integer", "intValue", "()I", false); break;
                case Type.LONG: out.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Long"); out.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Long", "longValue", "()J", false); break;
                case Type.FLOAT: out.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Float"); out.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Float", "floatValue", "()F", false); break;
                case Type.DOUBLE: out.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Double"); out.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Double", "doubleValue", "()D", false); break;
                case Type.ARRAY: out.visitTypeInsn(Opcodes.CHECKCAST, t.getInternalName()); break;
                case Type.OBJECT: out.visitTypeInsn(Opcodes.CHECKCAST, t.getInternalName()); break;
                default: break;
            }
        }

        private static int loadOpcode(Type t) {
            switch (t.getSort()) {
                case Type.LONG: return Opcodes.LLOAD;
                case Type.FLOAT: return Opcodes.FLOAD;
                case Type.DOUBLE: return Opcodes.DLOAD;
                case Type.OBJECT: case Type.ARRAY: return Opcodes.ALOAD;
                default: return Opcodes.ILOAD;
            }
        }

        private static int storeOpcode(Type t) {
            switch (t.getSort()) {
                case Type.LONG: return Opcodes.LSTORE;
                case Type.FLOAT: return Opcodes.FSTORE;
                case Type.DOUBLE: return Opcodes.DSTORE;
                case Type.OBJECT: case Type.ARRAY: return Opcodes.ASTORE;
                default: return Opcodes.ISTORE;
            }
        }
    }
}
