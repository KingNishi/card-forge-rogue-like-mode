import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import java.nio.file.*;
/** Rogue 2v2 (user 2026-12-10): you + an AI partner against two enemies. Small hooks in DuelScene, each a no-op
 *  outside a Rogue 2v2 fight:
 *  enter():       AdventureEventParticipant.getDeck() -> RogueCommandersScene.duoDeck(deck)   (own deck per seat)
 *                 LobbyPlayer.setName(name)           -> RogueCommandersScene.duoSetName(lp,name) (own name per seat)
 *                 CharacterSprite.getAvatar(int)      -> RogueCommandersScene.duoAvatar(sprite,i) (no index crash)
 *  addEffects():  returns early for the AI partner (enemy life bonus / start cards are for the enemies only)
 *  GameEnd():     Match.getWinner()                   -> RogueCommandersScene.duoWinner(match)  (your team won = you won) */
public class PatchRogueDuo {
 static final String H="forge/adventure/scene/RogueCommandersScene";
 public static void main(String[] args)throws Exception{
  ClassNode c=new ClassNode();new ClassReader(Files.readAllBytes(Path.of(args[0]))).accept(c,0);
  for(MethodNode m:c.methods)for(AbstractInsnNode n:m.instructions)if(n instanceof MethodInsnNode call&&call.owner.equals(H)&&call.name.startsWith("duo")){System.exit(2);return;}
  int deck=0,name=0,avatar=0,effects=0,winner=0;
  for(MethodNode m:c.methods){
   if(m.name.equals("enter")&&m.desc.equals("()V")){
    for(AbstractInsnNode n:m.instructions.toArray()){
     if(!(n instanceof MethodInsnNode call))continue;
     if(call.getOpcode()==Opcodes.INVOKEVIRTUAL&&call.name.equals("getDeck")&&call.owner.endsWith("AdventureEventParticipant")&&call.desc.equals("()Lforge/deck/Deck;")){
      m.instructions.insert(call,new MethodInsnNode(Opcodes.INVOKESTATIC,H,"duoDeck","(Lforge/deck/Deck;)Lforge/deck/Deck;",false));deck++;}
     else if(call.name.equals("setName")&&call.owner.equals("forge/LobbyPlayer")&&call.desc.equals("(Ljava/lang/String;)V")){
      m.instructions.set(call,new MethodInsnNode(Opcodes.INVOKESTATIC,H,"duoSetName","(Lforge/LobbyPlayer;Ljava/lang/String;)V",false));name++;}
     else if(call.name.equals("getAvatar")&&call.desc.equals("(I)Lcom/badlogic/gdx/graphics/g2d/Sprite;")){
      m.instructions.set(call,new MethodInsnNode(Opcodes.INVOKESTATIC,H,"duoAvatar","(Lforge/adventure/character/CharacterSprite;I)Lcom/badlogic/gdx/graphics/g2d/Sprite;",false));avatar++;}
    }
   }
   else if(m.name.equals("addEffects")&&m.desc.startsWith("(Lforge/game/player/RegisteredPlayer;")){
    InsnList pre=new InsnList();LabelNode go=new LabelNode();
    pre.add(new VarInsnNode(Opcodes.ALOAD,1));
    pre.add(new MethodInsnNode(Opcodes.INVOKESTATIC,H,"duoSkipEffects","(Lforge/game/player/RegisteredPlayer;)Z",false));
    pre.add(new JumpInsnNode(Opcodes.IFEQ,go));pre.add(new InsnNode(Opcodes.RETURN));pre.add(go);pre.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));
    m.instructions.insert(pre);effects++;
   }
   else if(m.name.equals("GameEnd")&&m.desc.equals("()V")){
    for(AbstractInsnNode n:m.instructions.toArray())
     if(n instanceof MethodInsnNode call&&call.owner.equals("forge/game/Match")&&call.name.equals("getWinner")){
      m.instructions.set(call,new MethodInsnNode(Opcodes.INVOKESTATIC,H,"duoWinner","(Lforge/game/Match;)Lforge/game/player/RegisteredPlayer;",false));winner++;}
   }
  }
  if(deck!=1||name!=1||avatar!=1||effects!=1||winner!=1)
   throw new IllegalStateException("DuelScene hooks: deck="+deck+" name="+name+" avatar="+avatar+" effects="+effects+" winner="+winner);
  ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);Files.write(Path.of(args[1]),w.toByteArray());
 }
}
