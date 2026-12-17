package util;

import org.objectweb.asm.*;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class ClassCollectorASM implements ClassCollector {


    @Override
    public ClassData collect(InputStream in) throws IOException {
        ClassReader cr = new ClassReader(in);
        CollectingVisitor v = new CollectingVisitor();
        cr.accept(v, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return v.toClassData();
    }

    private static final class CollectingVisitor extends ClassVisitor {

        private String name;
        private String superName;
        private int access;
        private String[] interfaces;

        // поля
        private int fieldCount;

        // методы
        private final List<MethodData> methods = new ArrayList<>();

        private int a, b, c;

        CollectingVisitor() {
            super(Opcodes.ASM9);
        }

        @Override
        public void visit(int version, int access, String name,
                          String signature, String superName, String[] interfaces) {
            this.name = name;
            this.access = access;
            this.superName = superName;
            this.interfaces = (interfaces == null) ? new String[0] : interfaces.clone();
        }

        @Override
        public FieldVisitor visitField(int access, String name, String descriptor,
                                       String signature, Object value) {
            fieldCount++;
            return null;
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor,
                                         String signature, String[] exceptions) {
            // записываем метод (даже если у него нет Code — абстрактный/native)
            methods.add(new MethodData(name, descriptor, access));
            return new CountingMethodVisitor();
        }

        ClassData toClassData() {
            return new ClassData(
                    name, superName, access, interfaces,
                    fieldCount, List.copyOf(methods),
                    a, b, c
            );
        }

        private final class CountingMethodVisitor extends MethodVisitor {
            CountingMethodVisitor() {
                super(Opcodes.ASM9);
            }

            @Override
            public void visitVarInsn(int opcode, int var) {

                switch (opcode) {
                    case Opcodes.ISTORE, Opcodes.LSTORE, Opcodes.FSTORE,
                            Opcodes.DSTORE, Opcodes.ASTORE -> a++;
                    default -> {
                    }
                }
            }

            @Override
            public void visitInsn(int opcode) {

                switch (opcode) {
                    case Opcodes.ISTORE, Opcodes.LSTORE, Opcodes.FSTORE,
                            Opcodes.DSTORE, Opcodes.ASTORE -> a++;
                    default -> {
                    }
                }
            }

            @Override
            public void visitIincInsn(int var, int increment) {

            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name,
                                        String descriptor, boolean isInterface) {

                switch (opcode) {
                    case Opcodes.INVOKEVIRTUAL, Opcodes.INVOKESTATIC,
                            Opcodes.INVOKESPECIAL, Opcodes.INVOKEINTERFACE -> b++;
                    default -> {
                    }
                }
            }

            @Override
            public void visitInvokeDynamicInsn(String name, String descriptor,
                                               Handle bootstrapMethodHandle,
                                               Object... bootstrapMethodArguments) {

                b++;
            }

            @Override
            public void visitJumpInsn(int opcode, Label label) {

                switch (opcode) {
                    case Opcodes.IFEQ, Opcodes.IFNE, Opcodes.IFLT, Opcodes.IFGE,
                            Opcodes.IFGT, Opcodes.IFLE,
                            Opcodes.IF_ICMPEQ, Opcodes.IF_ICMPNE, Opcodes.IF_ICMPLT,
                            Opcodes.IF_ICMPGE, Opcodes.IF_ICMPGT, Opcodes.IF_ICMPLE,
                            Opcodes.IF_ACMPEQ, Opcodes.IF_ACMPNE,
                            Opcodes.IFNULL, Opcodes.IFNONNULL -> c++;

                    default -> {
                    }
                }
            }

            @Override
            public void visitTableSwitchInsn(int min, int max, Label dflt, Label... labels) {
                c++;
            }

            @Override
            public void visitLookupSwitchInsn(Label dflt, int[] keys, Label[] labels) {
                c++;
            }
        }
    }
}
