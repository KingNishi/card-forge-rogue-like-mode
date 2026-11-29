package forge.screens.match.views;

import forge.Forge;
import forge.toolbox.FDisplayObject;
import forge.toolbox.FScrollPane;
import java.util.List;
import java.lang.reflect.Field;

/**
 * Mana pool (W U B R G C) layout. Forge puts the six labels into a 2 x 3 grid in landscape, made for a tall side panel.
 * The Arena-style battle HUD gives the pool a wide, flat strip instead: the cells became huge and flat, symbols and counts
 * were clipped and overlapped, and taps on the symbols missed. Wide areas now get one centred row of compact cells;
 * everything else keeps Forge's layout. VManaPool.layoutAndGetScrollBounds is routed here by PatchManaPoolLayout.
 */
public final class ManaPoolLayoutMod {
 private ManaPoolLayoutMod(){}
 /** share of the wide display area the circles use (top); PromptStyleMod keeps its panel below it */
 public static final float ROW=.6f;

 public static FScrollPane.ScrollBounds layout(List<? extends FDisplayObject> labels,float w,float h){
  int n=labels.size();
  if(n==0)return new FScrollPane.ScrollBounds(w,h);
  boolean horizontal=!Forge.isLandscapeMode()||Forge.altZoneTabs&&"Horizontal".equalsIgnoreCase(Forge.altZoneTabMode);
  if(horizontal||w>h*2.2f){
   // the circles keep the upper ROW of the area: a long payment / trigger text grows up from the prompt bar into the
   // lower part (PromptStyleMod.manaRoom) - it covered the circles (user 2026-10-19 "clipping wenn der mana screen offen ist")
   float rh=horizontal?h:h*ROW;
   // the symbol only gets what is left of the cell after the count (ManaLabel.draw: height - capHeight - 3/4 capHeight); with
   // the big 4K font that was nothing - the symbols shrank to dots (user 2026-11-29 "mana pool kaputt ... keine icons")
   float cap=forge.assets.FSkinFont.get(16).getCapHeight();rh=Math.min(h,Math.max(rh,cap*3.4f));
   float cell=horizontal?w/n:Math.min(w/n,Math.max(56,rh*1.15f));   // compact cells, centred
   float x=(w-cell*n)/2;
   for(FDisplayObject l:labels){l.setBounds(x,0,cell,rh);x+=cell;}
  }else{                                                            // Forge's original 2 x 3 grid
   float lw=w/2,lh=h/3,x=0,y=0;int count=0;
   for(FDisplayObject l:labels){l.setBounds(x,y,lw,lh);if(++count%2==0){x=0;y+=lh;}else x+=lw;}
  }
  return new FScrollPane.ScrollBounds(w,h);
 }

 private static java.lang.reflect.Field fImage,fText;
 /** VManaPool.ManaLabel.draw (patched): one big mana symbol with the count right on it (user 2026-11-29 "ich will die zahlen
  *  direkt auf den icons drauf haben"); an empty colour is dimmed. false = Forge draws it the old way. */
 public static boolean drawLabel(FDisplayObject l,forge.Graphics g){
  try{
   if(fImage==null){Class<?> c=l.getClass();Field i=c.getDeclaredField("image"),t=c.getDeclaredField("text");i.setAccessible(true);t.setAccessible(true);fImage=i;fText=t;}
   forge.assets.FImage img=(forge.assets.FImage)fImage.get(l);String text=String.valueOf(fText.get(l));
   float w=l.getWidth(),h=l.getHeight(),s=Math.min(w,h)*.92f,x=(w-s)/2,y=(h-s)/2;
   if(l.isHovered())g.fillRect(new com.badlogic.gdx.graphics.Color(.2f,.78f,.59f,.3f),0,0,w,h);
   boolean empty="0".equals(text.trim());
   if(empty)g.setAlphaComposite(.45f);
   try{g.drawImage(img,x,y,s,s);}finally{if(empty)g.resetAlphaComposite();}
   g.drawOutlinedText(text,forge.assets.FSkinFont.forHeight(s*.5f),empty?new com.badlogic.gdx.graphics.Color(1,1,1,.8f):com.badlogic.gdx.graphics.Color.WHITE,
    com.badlogic.gdx.graphics.Color.BLACK,x,y,s,s,false,com.badlogic.gdx.utils.Align.center,true);
   return true;
  }catch(Throwable e){return false;}
 }
}
