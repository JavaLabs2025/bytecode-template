package util;

import org.objectweb.asm.Opcodes;

import java.util.List;

public record ClassData(
        String name,
        String superName,
        int access,
        String[] interfaces,
        int fieldCount,
        List<MethodData> methods,
        int a, int b, int c
) {
    public boolean isInterface() {
        return (access & org.objectweb.asm.Opcodes.ACC_INTERFACE) != 0;
    }
    public boolean isModule() {
        return (access & org.objectweb.asm.Opcodes.ACC_MODULE) != 0;
    }
}
