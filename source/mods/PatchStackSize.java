import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import java.nio.file.*;
/** VStack + VStack$StackInstanceDisplay: GETSTATIC VStack.CARD_WIDTH / CARD_HEIGHT / FONT -> StackSizeMod.cardW / cardH / font,
 *  and the 0.35 screen-width factor of the stack list -> StackSizeMod.widthFrac (not in static init). */
public class PatchStackSize {
 public static void main(String[] args)throws Exception{
  ClassNode c=new ClassNode();new ClassReader(Files.readAllBytes(Paths.get(args[0]))).accept(c,0);
  String V="forge/screens/match/views/VStack",H="forge/screens/match/views/StackSizeMod";int count=0;
  for(MethodNode m:c.methods){
   if(m.name.equals("<clinit>"))continue;
   for(AbstractInsnNode n:m.instructions.toArray()){
    if(n instanceof MethodInsnNode call&&call.owner.equals(H)){System.exit(2);return;}
    if(n.getOpcode()==Opcodes.GETSTATIC&&n instanceof FieldInsnNode f&&f.owner.equals(V)){
     String to=f.name.equals("CARD_WIDTH")?"cardW":f.name.equals("CARD_HEIGHT")?"cardH":f.name.equals("FONT")?"font":null;
     if(to!=null){m.instructions.set(n,new MethodInsnNode(Opcodes.INVOKESTATIC,H,to,"()"+f.desc,false));count++;}
    }
    if(m.name.equals("updateAndGetPaneSize")&&n instanceof LdcInsnNode l&&l.cst instanceof Float v&&Math.abs(v-.35f)<1e-6){
     m.instructions.set(n,new MethodInsnNode(Opcodes.INVOKESTATIC,H,"widthFrac","()F",false));count++;}
   }
  }
  if(count==0){System.err.println("nothing to patch in "+c.name);System.exit(3);return;}
  ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);Files.write(Paths.get(args[1]),w.toByteArray());
  System.out.println(c.name+": "+count);
 }
}
