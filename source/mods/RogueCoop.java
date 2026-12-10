package forge.adventure.util;

import com.badlogic.gdx.Gdx;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.game.GameType;
import forge.game.player.RegisteredPlayer;
import forge.gamemodes.match.GameLobby;
import forge.gamemodes.match.HostedMatch;
import forge.gamemodes.match.LobbySlot;
import forge.gamemodes.match.LobbySlotType;
import forge.gamemodes.net.ChatMessage;
import forge.gamemodes.net.client.ClientGameLobby;
import forge.gamemodes.net.event.MessageEvent;
import forge.gamemodes.net.event.UpdateLobbyPlayerEvent;
import forge.gamemodes.net.server.FServerManager;
import forge.gamemodes.net.server.ServerGameLobby;
import forge.gui.interfaces.IGuiGame;
import forge.interfaces.IGameController;
import forge.interfaces.ILobbyListener;
import forge.interfaces.IUpdateable;
import forge.localinstance.properties.ForgeNetPreferences.FNetPref;
import forge.model.FModel;
import java.util.*;
import java.util.function.IntConsumer;

/** 2-player Rogue run (user 2026-12-10 "2 player ... ja bau das"). The host plays the run as usual; a friend joins over LAN
 *  with Online Mode > Join (host IP) and takes the partner seat in every 2v2 fight. Everything stays on the host: map, gold,
 *  relics and the friend's run deck. Between fights the friend picks a reward package through a choice dialog on the
 *  remote screen, then reconnects for the next fight (a fresh connection per game, like the LAN rematch).
 *  Host side only; the joining PC runs the normal RogueLan client (messages "ROGUECOOP|..." in RogueLan.join). */
public final class RogueCoop {
 private RogueCoop(){}
 static ServerGameLobby lobby;
 static volatile String guestName,guestCommander,error;static volatile Deck guestDeck;static volatile boolean everJoined;static volatile long lostAt;
 static volatile IGuiGame fightGui;static volatile RegisteredPlayer fightSeat;
 public static boolean hosting(){return lobby!=null;}
 public static String guestName(){return guestName;}
 public static String guestCommander(){return guestCommander;}
 public static Deck guestDeck(){return guestDeck;}
 public static String error(){return error;}

 /** opens the LAN table (port of the LAN mode); idempotent */
 public static synchronized void host(String hostName,Deck hostDeck){
  if(lobby!=null)return;error=null;
  try{
   try{FModel.getNetPreferences().setPref(FNetPref.UPnP,"NEVER");FModel.getNetPreferences().save();}catch(Throwable ignored){}
   FServerManager server=FServerManager.getInstance();
   ServerGameLobby l=new ServerGameLobby();
   server.startServer(RogueLan.PORT);
   server.setLobby(l);
   l.setListener(new IUpdateable(){
    @Override public void update(boolean full){server.updateLobbyState();refresh();}
    @Override public void update(int slot,LobbySlotType type){}});
   server.setLobbyListener(new ILobbyListener(){
    @Override public void message(String source,String message,ChatMessage.MessageType type){}
    @Override public void update(GameLobby.GameLobbyData data,int slot){}
    @Override public void close(){}
    @Override public ClientGameLobby getLobby(){return null;}});
   l.applyVariant(GameType.Commander);
   server.updateSlot(0,UpdateLobbyPlayerEvent.nameUpdate(hostName));
   if(hostDeck!=null)server.updateSlot(0,UpdateLobbyPlayerEvent.deckUpdate(hostDeck));
   server.updateSlot(0,UpdateLobbyPlayerEvent.isReadyUpdate(true));
   lobby=l;
  }catch(Throwable t){
   System.err.println("[RogueCoop] host "+t);
   boolean port=false;for(Throwable c=t;c!=null;c=c.getCause())port|=c instanceof java.net.BindException;
   error=port?"The LAN port is taken - close the Online Mode table or an old game first.":"LAN table could not open: "+t.getMessage();
   try{FServerManager.getInstance().stopServer();}catch(Throwable ignored){}
  }
 }
 public static synchronized void stop(){
  if(lobby==null)return;
  try{send("end");}catch(Throwable ignored){}
  try{FServerManager.getInstance().stopServer();}catch(Throwable t){System.err.println("[RogueCoop] stop "+t);}
  lobby=null;guestName=guestCommander=null;guestDeck=null;everJoined=false;fightGui=null;fightSeat=null;
 }
 /** seat 1 changed: remember who sits there and with which deck */
 static void refresh(){
  ServerGameLobby l=lobby;if(l==null||l.getNumberOfSlots()<2)return;
  LobbySlot s=l.getSlot(1);
  boolean in=s!=null&&s.getType()==LobbySlotType.REMOTE&&s.getDeck()!=null;
  if(in){guestName=s.getName();guestDeck=s.getDeck();everJoined=true;lostAt=0;
   try{guestCommander=s.getDeck().get(DeckSection.Commander).toFlatList().get(0).getName();}catch(Throwable t){guestCommander=null;}}
  else if(guestName!=null&&lostAt==0)lostAt=System.currentTimeMillis();
 }
 /** the friend sits at the table with a deck and pressed ready */
 public static boolean guestReady(){
  ServerGameLobby l=lobby;if(l==null||l.getNumberOfSlots()<2)return false;
  LobbySlot s=l.getSlot(1);
  return s!=null&&s.getType()==LobbySlotType.REMOTE&&s.isReady()&&s.getDeck()!=null&&FServerManager.getInstance().findClientByIndex(1)!=null;
 }
 /** the friend played with us and is reconnecting right now (fresh connection between fights) */
 public static boolean guestReconnecting(){return everJoined&&!guestReady()&&lostAt>0&&System.currentTimeMillis()-lostAt<30000;}
 public static boolean everJoined(){return everJoined;}
 public static void send(String what){
  if(lobby==null)return;
  try{FServerManager.getInstance().broadcast(new MessageEvent("Rogue","ROGUECOOP|"+what));}catch(Throwable t){System.err.println("[RogueCoop] send "+t);}
 }

 /** DuelScene start hook: the partner seat (team 0, not this PC's player) becomes the friend. false = stays the AI */
 public static boolean prepare(HostedMatch hm,List<RegisteredPlayer> players,Map<RegisteredPlayer,IGuiGame> guis){
  fightGui=null;fightSeat=null;
  try{
   if(!guestReady())return false;
   RegisteredPlayer seat=null;
   for(RegisteredPlayer rp:players)if(rp.getTeamNumber()==0&&rp.getPlayer()!=forge.player.GamePlayerUtil.getGuiPlayer())seat=rp;
   if(seat==null)return false;
   IGuiGame g=FServerManager.getInstance().getGui(1);if(g==null)return false;
   String n=guestName==null||guestName.isBlank()?"Friend":guestName;
   forge.LobbyPlayer lp=forge.player.GamePlayerUtil.getGuiPlayer(n,0,0,false);
   seat.setPlayer(lp);
   guis.put(seat,g);
   // the server routes the friend's clicks through the lobby's controller map (GameLobby.getController(slot))
   java.lang.reflect.Field gc=GameLobby.class.getDeclaredField("gameControllers");gc.setAccessible(true);
   @SuppressWarnings("unchecked") HashMap<LobbySlot,IGameController> map=(HashMap<LobbySlot,IGameController>)gc.get(lobby);map.clear();
   hm.gameControllers=map;
   java.lang.reflect.Field hf=GameLobby.class.getDeclaredField("hostedMatch");hf.setAccessible(true);hf.set(lobby,hm);   // isMatchActive: a dropped friend keeps the seat for a reconnect
   fightGui=g;fightSeat=seat;
   return true;
  }catch(Throwable t){System.err.println("[RogueCoop] prepare "+t);fightGui=null;fightSeat=null;return false;}
 }
 /** after HostedMatch.startMatch: the friend's controller under seat 1 */
 public static void started(HostedMatch hm){
  try{
   if(fightSeat==null||hm==null||hm.getGame()==null||lobby==null)return;
   java.lang.reflect.Field gc=GameLobby.class.getDeclaredField("gameControllers");gc.setAccessible(true);
   @SuppressWarnings("unchecked") HashMap<LobbySlot,IGameController> map=(HashMap<LobbySlot,IGameController>)gc.get(lobby);
   for(forge.game.player.Player p:hm.getGame().getPlayers())
    if(p.getRegisteredPlayer()==fightSeat&&p.getController() instanceof IGameController c){map.remove(null);map.put(lobby.getSlot(1),c);}
  }catch(Throwable t){System.err.println("[RogueCoop] started "+t);}
 }
 public static boolean friendInFight(){return fightGui!=null;}
 /** after a fight with the friend: their reward choice (null = none), then the table is reset and the friend reconnects */
 public static void afterFight(List<String> choices,String title,IntConsumer picked,boolean runOver,String info){
  IGuiGame g=fightGui;fightGui=null;fightSeat=null;
  new Thread(()->{
   int idx=-1;
   try{
    if(g!=null&&choices!=null&&!choices.isEmpty()){
     List<String> opts=new ArrayList<>(choices);opts.add("Skip");
     String c=g.one(title,opts);idx=c==null?-1:choices.indexOf(c);}
   }catch(Throwable t){System.err.println("[RogueCoop] reward "+t);}
   final int pick=idx;
   if(pick>=0&&picked!=null)Gdx.app.postRunnable(()->picked.accept(pick));
   try{
    FServerManager s=FServerManager.getInstance();s.clearPlayerGuis();
    ServerGameLobby l=lobby;if(l!=null&&l.getNumberOfSlots()>1&&l.getSlot(1)!=null)l.getSlot(1).setIsReady(false);
    s.updateLobbyState();
   }catch(Throwable t){System.err.println("[RogueCoop] reset "+t);}
   if(info!=null)send("info|"+info);
   send(runOver?"end":"again");
  },"RogueCoop-after").start();
 }
}
