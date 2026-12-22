package io.github.nuanki.memepulse;

/** Central palette shared by both themes. All text/accent pairs meet AA contrast. */
final class Appearance {
    static final String SYSTEM="system", LIGHT="light", DARK="dark";
    static final String DEFAULT_ACCENT="blue";
    static final class Accent {
        final String id,label;final int light,dark;
        Accent(String id,String label,int light,int dark){this.id=id;this.label=label;this.light=light;this.dark=dark;}
        int color(boolean isDark){return isDark?dark:light;}
    }
    static final Accent[] ACCENTS={
        new Accent("blue","Azul",0xff1c69c2,0xff78aeed),
        new Accent("teal","Turquesa",0xff007876,0xff63c9be),
        new Accent("green","Verde",0xff277343,0xff87d394),
        new Accent("amber","Ámbar",0xff965900,0xffffc267),
        new Accent("orange","Naranja",0xffad4212,0xffff9f72),
        new Accent("red","Rojo",0xffb3262e,0xffff9297),
        new Accent("pink","Rosa",0xffa13875,0xfff3a0c7),
        new Accent("purple","Morado",0xff6b4cb4,0xffc1a8ff)
    };
    static String theme(String mode){return LIGHT.equals(mode)||DARK.equals(mode)?mode:SYSTEM;}
    static boolean dark(String mode,boolean systemDark){return DARK.equals(mode)||(SYSTEM.equals(theme(mode))&&systemDark);}
    static Accent accent(String id){for(Accent a:ACCENTS)if(a.id.equals(id))return a;return ACCENTS[0];}
    static int accentInk(boolean dark){return dark?0xff171717:0xffffffff;}
}
