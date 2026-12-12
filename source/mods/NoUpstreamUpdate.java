package forge.app;

/** Rogue Commanders has its own updater (itch / Update ZIP): Forge's startup check against the upstream snapshot
 *  ("A new version of Forge is available ... Update Now") would replace the modded game with plain Forge, so it is
 *  skipped and the game loads straight away (2026-12-12). -Dforge.upstreamUpdates=true restores the old check. */
public final class NoUpstreamUpdate {
 private NoUpstreamUpdate(){}
 public static void checkForUpdates(boolean exited,Runnable runnable){
  if(exited)return;
  try{java.lang.reflect.Method run=forge.assets.AssetsDownloader.class.getDeclaredMethod("run",Runnable.class);
   run.setAccessible(true);run.invoke(null,runnable);}
  catch(Exception e){e.printStackTrace();if(runnable!=null)new Thread(runnable,"load game resources").start();}
 }
}
