package org.example.metrics;

import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.util.Map;

public final class AbcCollector {
    private long assignments;
    private long branches;
    private long conditions;

    AbcCollector() {
    }

    void beginClass() {
        assignments = 0;
        branches = 0;
        conditions = 0;
    }

    MethodVisitor newMethodVisitor(int api, MethodVisitor next) {
        return new MethodVisitor(api, next) {
            @Override
            public void visitVarInsn(int opcode, int varIndex) {
                if (opcode >= Opcodes.ISTORE && opcode <= Opcodes.ASTORE) {
                    assignments++;
                }
                super.visitVarInsn(opcode, varIndex);
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
                branches++;
                super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
            }

            @Override
            public void visitInvokeDynamicInsn(String name, String descriptor, Handle bootstrap, Object... arguments) {
                branches++;
                super.visitInvokeDynamicInsn(name, descriptor, bootstrap, arguments);
            }

            @Override
            public void visitJumpInsn(int opcode, Label label) {
                boolean conditionalJump = (opcode >= Opcodes.IFEQ && opcode <= Opcodes.IF_ACMPNE)
                        || opcode == Opcodes.IFNULL || opcode == Opcodes.IFNONNULL;
                if (conditionalJump) {
                    conditions++;
                }
                super.visitJumpInsn(opcode, label);
            }

            @Override
            public void visitTableSwitchInsn(int min, int max, Label defaultLabel, Label... labels) {
                conditions++;
                super.visitTableSwitchInsn(min, max, defaultLabel, labels);
            }

            @Override
            public void visitLookupSwitchInsn(Label defaultLabel, int[] keys, Label[] labels) {
                conditions++;
                super.visitLookupSwitchInsn(defaultLabel, keys, labels);
            }
        };
    }

    AbcMetrics toMetrics() {
        return new AbcMetrics(assignments, branches, conditions);
    }

    public record AbcMetrics(long assignments, long branches, long conditions) {
        public double value() {
            return Math.sqrt((double) assignments * assignments
                    + (double) branches * branches
                    + (double) conditions * conditions);
        }
    }

    public record AbcReport(Map<String, AbcMetrics> byClass, AbcMetrics project) {
    }
}
