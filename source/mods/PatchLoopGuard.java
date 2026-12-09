import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
/** MagicStack.resolveStack(): first line "if (LoopGuardMod.beforeResolve(this.game)) return;" (endless loop guard, 2026-12-09) */
public class PatchLoopGuard {
 public static void main(String[] args)throws Exception{
  ClassNode c=new ClassNode();new ClassReader(Files.readAllBytes(Path.of(args[0]))).accept(c,0);
  String helper="forge/game/zone/LoopGuardMod";boolean found=false;
  for(MethodNode m:c.methods){
   if(!m.name.equals("resolveStack")||!m.desc.equals("()V"))continue;
   found=true;
   for(var n:m.instructions.toArray())if(n instanceof MethodInsnNode call&&call.owner.equals(helper)){
    if(args.length>1)Files.write(Path.of(args[1]),Files.readAllBytes(Path.of(args[0])));System.out.println("Already patched");System.exit(2);}
   InsnList code=new InsnList();LabelNode original=new LabelNode();
   code.add(new VarInsnNode(Opcodes.ALOAD,0));
   code.add(new FieldInsnNode(Opcodes.GETFIELD,"forge/game/zone/MagicStack","game","Lforge/game/Game;"));
   code.add(new MethodInsnNode(Opcodes.INVOKESTATIC,helper,"beforeResolve","(Lforge/game/Game;)Z",false));
   code.add(new JumpInsnNode(Opcodes.IFEQ,original));
   code.add(new InsnNode(Opcodes.RETURN));
   code.add(original);code.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));
   m.instructions.insert(code);
  }
  if(!found)throw new IllegalStateException("MagicStack.resolveStack missing");
  ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(writer);
  Files.write(Path.of(args.length>1?args[1]:args[0]),writer.toByteArray());System.out.println("Patched MagicStack.resolveStack (loop guard)");
 }
}
