package io.github.nuanki.memepulse;

import android.content.Context;

/** Native dialog/input accent matches the selected accessible foreground hue. */
final class AppearanceTheme {
    static int overlay(Context c,String id,boolean dark){
        String name="MemePulseAccent_"+Appearance.accent(id).id+(dark?"_dark":"_light");
        return c.getResources().getIdentifier(name,"style",c.getPackageName());
    }
}
