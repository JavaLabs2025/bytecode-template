package util;

public record MethodData(
        String name,
        String descriptor,
        int access
) {
    public boolean isConstructor() {
        return name.equals("<init>") || name.equals("<clinit>");
    }
    public boolean isSyntheticOrBridge() {
        return (access & (org.objectweb.asm.Opcodes.ACC_SYNTHETIC
                | org.objectweb.asm.Opcodes.ACC_BRIDGE)) != 0;
    }
}
