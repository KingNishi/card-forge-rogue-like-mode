package forge.screens.match.views;

import forge.assets.FSkinFont;

/** Battle settings "Stack (spells waiting)" (user 2026-12-11): card pictures, text and width of the stack list scale with the
 *  size setting. PatchStackSize swaps VStack's CARD_WIDTH / CARD_HEIGHT / FONT reads and its 35 % width for these calls. */
public final class StackSizeMod {
 private StackSizeMod(){}
 static float f(){try{return forge.adventure.util.BattleUiSettings.size(forge.adventure.util.BattleUiSettings.STACK);}catch(Throwable t){return 1;}}
 public static float cardW(){return Math.round(VStack.CARD_WIDTH*f());}
 public static float cardH(){return Math.round(VStack.CARD_HEIGHT*f());}
 public static FSkinFont font(){return FSkinFont.get(Math.max(8,Math.round(11*f())));}
 public static float widthFrac(){return Math.max(.2f,Math.min(.5f,.35f*f()));}
}
