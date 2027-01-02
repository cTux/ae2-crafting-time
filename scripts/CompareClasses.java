import java.io.DataInputStream;
import java.util.Arrays;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** Compare class pairs without source positions. Never load or rewrite the release JARs. */
class CompareClasses {
    private static byte[] read(DataInputStream input) throws Exception {
        var reader = new ClassReader(input.readNBytes(input.readInt()));
        var writer = new ClassWriter(0);
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(
                    int access, String name, String descriptor, String signature, String[] exceptions) {
                return new MethodVisitor(
                        Opcodes.ASM9, super.visitMethod(access, name, descriptor, signature, exceptions)) {
                    @Override
                    public void visitLineNumber(int line, Label start) {}

                    @Override
                    public void visitLocalVariable(
                            String local, String type, String generic, Label start, Label end, int index) {
                        // javac uses the source offset in names for pattern matching temporaries.
                        if (local.matches("patt[0-9]+\\$temp")) local = "patt$temp";
                        super.visitLocalVariable(local, type, generic, start, end, index);
                    }
                };
            }
        }, 0);
        return writer.toByteArray();
    }

    public static void main(String[] args) throws Exception {
        var input = new DataInputStream(System.in);
        for (int left = input.readInt(); left > 0; left--) {
            System.out.write(Arrays.equals(read(input), read(input)) ? 1 : 0);
        }
        System.out.flush();
    }
}
