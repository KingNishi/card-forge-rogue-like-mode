package forge.game.zone;

import forge.game.Game;
import forge.game.GameEndReason;
import forge.game.card.Card;
import forge.game.phase.PhaseHandler;
import forge.game.player.Player;
import forge.game.player.PlayerCollection;
import forge.game.spellability.SpellAbility;
import forge.gui.FThreads;
import forge.gui.GuiBase;
import forge.gui.util.SOptionPane;

/** Endless loop guard (user 2026-12-09: "infinite unstoppable tokens -> pop-up, quit as a draw or keep going; don't ask too early").
 *  CR 104.4b: a mandatory loop nobody can stop makes the game a draw. Forge itself only draws silently for a stack > 999 or a
 *  mandatory untargeted trigger repeating 50x; every other runaway loop (targeted or optional triggers on auto-yield, AI
 *  ping-pong) runs until memory runs out. Hook: first line of MagicStack.resolveStack (game thread), see PatchLoopGuard.
 *  A run counts consecutive resolutions in one step; it restarts on every phase/turn change and whenever the human casts or
 *  activates something himself (then the loop is his choice). It asks only when the run is long AND repeats few sources:
 *  >= 500 tokens within >= 100 resolutions, or >= 1000 resolutions. "Keep going" doubles both limits for this game.
 *  Only games with a local human (simulated AI copies and AI-vs-AI are ignored). Per resolution: a few compares, no allocation. */
public final class LoopGuardMod {
 static final int TOKENS=500, TOKEN_RESOLUTIONS=100, RESOLUTIONS=1000, RING=64, MAX_SOURCES=16;
 private static int gameId=Integer.MIN_VALUE, ignoredId=Integer.MIN_VALUE, turn=-1, count, tokenBase, factor=1;
 private static Object phase;
 private static final int[] ring=new int[RING];
 private LoopGuardMod(){}

 /** @return true when the game is over and the resolution must be skipped */
 public static boolean beforeResolve(Game game){
  try{
   if(game==null)return false;
   int id=game.getId();
   if(id!=gameId){
    if(id==ignoredId||!humanGame(game)){ignoredId=id;return false;}
    gameId=id;factor=1;turn=-1;phase=null;
   }
   PhaseHandler ph=game.getPhaseHandler();
   SpellAbility sa=game.getStack().peekAbility();
   int t=ph.getTurn();Object p=ph.getPhase();
   if(t!=turn||p!=phase||humanAction(sa)){turn=t;phase=p;restart(game);}
   Card host=sa==null?null:sa.getHostCard();
   String name=host==null?null:host.getName();
   ring[count&(RING-1)]=name==null?0:name.hashCode();
   count++;
   if(count<TOKEN_RESOLUTIONS*factor||(count&31)!=0)return false;   // checks only every 32 resolutions of a long run
   boolean tokens=tokensCreated(game)-tokenBase>=TOKENS*factor;
   if(!tokens&&count<RESOLUTIONS*factor)return false;
   if(!repeating())return false;
   return ask(game,tokens,sa);
  }catch(RuntimeException e){return false;}
 }

 static boolean humanGame(Game game){
  if(game.getMaingame()!=null)return false;
  PlayerCollection ps=game.getPlayers();
  for(int i=0;i<ps.size();i++)if(!ps.get(i).isAI())return true;
  return false;
 }

 /** the human cast or activated this himself (not a trigger, not a copy): he is taking decisions, no unstoppable loop */
 static boolean humanAction(SpellAbility sa){
  if(sa==null||sa.isTrigger()||sa.isCopied())return false;
  Player p=sa.getActivatingPlayer();
  return p!=null&&!p.isAI();
 }

 static int tokensCreated(Game game){
  PlayerCollection ps=game.getPlayers();int n=0;
  for(int i=0;i<ps.size();i++)n+=ps.get(i).getNumTokenCreatedThisTurn();
  return n;
 }

 static void restart(Game game){count=0;tokenBase=tokensCreated(game);}

 /** the last 64 resolutions come from at most 16 different card names: a loop, not a big but varied turn */
 static boolean repeating(){
  int distinct=0;
  outer:
  for(int i=0;i<RING;i++){
   for(int j=0;j<i;j++)if(ring[j]==ring[i])continue outer;
   if(++distinct>MAX_SOURCES)return false;
  }
  return true;
 }

 static boolean ask(Game game,boolean tokens,SpellAbility sa){
  factor*=2;restart(game);   // "Keep going": ask again only after twice as long
  if(GuiBase.getInterface()==null||FThreads.isGuiThread())return false;   // the dialog must block the game thread, never the GUI thread
  Player who=sa==null?null:sa.getActivatingPlayer();
  boolean ai=who!=null&&who.isAI();
  String what=tokens?(ai?"Your opponent is making infinite tokens without a way to stop it.":"You are trying to make infinite tokens without a way to stop it.")
                    :"The game is stuck in an endless loop that nobody can stop.";
  boolean quit=SOptionPane.showConfirmDialog(what+"\n\nDo you want to quit the battle? The game ends in a draw - you can retry.",
   "Endless loop","Quit (draw)","Keep going",false);   // blocks this (game) thread until the player answers
  if(game.isGameOver())return true;
  if(!quit)return false;
  PlayerCollection ps=game.getPlayers();
  for(int i=0;i<ps.size();i++)ps.get(i).intentionalDraw();   // same as Forge's own CR 104.4b draw in MagicStack.add
  game.setGameOver(GameEndReason.Draw);
  return true;
 }
}
