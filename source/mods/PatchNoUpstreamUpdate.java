import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import java.nio.file.*;
/** forge.assets.AssetsDownloader.checkForUpdates(boolean,Runnable): body replaced by forge.app.NoUpstreamUpdate
 *  (no upstream "Update Now" dialog, the mod has its own updater; 2026-12-12). Idempotent (exit 2). */
public class PatchNoUpstreamUpdate {
 public static void main(String[] args)throws Exception{
  ClassNode c=new ClassNode();new ClassReader(Files.readAllBytes(Paths.get(args[0]))).accept(c,0);int edits=0;
  if(c.name.equals("forge/assets/AssetsDownloader"))for(MethodNode m:c.methods){
   if(!m.name.equals("checkForUpdates")||!m.desc.equals("(ZLjava/lang/Runnable;)V"))continue;
   boolean done=false;
   for(AbstractInsnNode n:m.instructions.toArray())done|=n instanceof MethodInsnNode call&&call.owner.equals("forge/app/NoUpstreamUpdate");
   if(done)continue;
   InsnList l=new InsnList();
   l.add(new VarInsnNode(Opcodes.ILOAD,0));l.add(new VarInsnNode(Opcodes.ALOAD,1));
   l.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"forge/app/NoUpstreamUpdate","checkForUpdates","(ZLjava/lang/Runnable;)V",false));
   l.add(new InsnNode(Opcodes.RETURN));
   m.instructions=l;m.tryCatchBlocks.clear();m.localVariables=null;
   if(m.visibleLocalVariableAnnotations!=null)m.visibleLocalVariableAnnotations=null;
   edits++;
  }
  if(edits==0){System.exit(2);return;}
  ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);Files.write(Paths.get(args[1]),w.toByteArray());
 }
}
