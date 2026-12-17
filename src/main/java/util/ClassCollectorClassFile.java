package util;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.*;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.instruction.*;
import java.util.ArrayList;
import java.util.List;
import java.lang.constant.ClassDesc;

public class ClassCollectorClassFile implements ClassCollector {

    @Override
    public ClassData collect(InputStream in) throws IOException {
        byte[] bytes = in.readAllBytes();
        ClassModel cm = ClassFile.of().parse(bytes);
        String name = cm.thisClass().asInternalName();
        String superName = cm.superclass()
                .map(ClassEntry::asInternalName)
                .orElse(null);
        int access = cm.flags().flagsMask();
        String[] interfaces = cm.interfaces().stream()
                .map(ClassEntry::asInternalName)
                .toArray(String[]::new);

        int fieldCount = cm.fields().size();

        List<MethodData> methods = new ArrayList<>();
        int totalA = 0, totalB = 0, totalC = 0;

        for (MethodModel mm : cm.methods()) {
            String mName = mm.methodName().stringValue();
            String mDesc = mm.methodType().stringValue();
            int mAccess = mm.flags().flagsMask();
            methods.add(new MethodData(mName, mDesc, mAccess));

            // Методы с кодом
            if (mm.code().isPresent()) {
                int[] abc = countAbc(mm.code().get());
                totalA += abc[0];
                totalB += abc[1];
                totalC += abc[2];
            }
        }

        return new ClassData(name, superName, access, interfaces,
                fieldCount, methods, totalA, totalB, totalC);
    }
    private static int[] countAbc(CodeModel code) {
        int a = 0, b = 0, c = 0;
        for (CodeElement e : code) {
            if (e instanceof StoreInstruction) {
                a++;
            } else if (e instanceof InvokeInstruction) {
                b++;
            } else if (e instanceof InvokeDynamicInstruction) {
                b++;
            } else if (e instanceof BranchInstruction bi) {
                if (bi.opcode() != Opcode.GOTO) {
                    c++;
                }
            } else if (e instanceof TableSwitchInstruction) {
                c++;
            } else if (e instanceof LookupSwitchInstruction) {
                c++;
            }
        }
        return new int[]{a, b, c};
    }
}
