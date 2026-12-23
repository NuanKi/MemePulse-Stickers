package io.github.nuanki.memepulse;

/** Shared accent colors; only foreground contrast adapts to the theme. */
final class Appearance {
    static final String SYSTEM="system", LIGHT="light", DARK="dark";
    static final String DEFAULT_ACCENT="blue";
    static final int ACCENT_INK=0xff171717;
    static final class Accent {
        final String id,label;final int color;
        Accent(String id,String label,int color){this.id=id;this.label=label;this.color=color;}
        int color(boolean ignored){return color;}
        int foreground(boolean dark){
            // Ensure small text and icons contrast with every neutral surface.
            int surface=dark?0xff3b3b3b:0xffeeedeb;
            if(contrast(color,surface)>=4.5)return color;
            for(int pct=95;pct>=0;pct-=5){
                int r=((color>>16)&255)*pct/100,g=((color>>8)&255)*pct/100,b=(color&255)*pct/100;
                int candidate=0xff000000|(r<<16)|(g<<8)|b;
                if(contrast(candidate,surface)>=4.5)return candidate;
            }
            return dark?0xffffffff:ACCENT_INK;
        }
    }
    static final Accent[] ACCENTS={
        new Accent("blue","Azul",0xff78aeed),
        new Accent("teal","Turquesa",0xff63c9be),
        new Accent("green","Verde",0xff87d394),
        new Accent("amber","Ámbar",0xffffc267),
        new Accent("orange","Naranja",0xffff9f72),
        new Accent("red","Rojo",0xffff9297),
        new Accent("pink","Rosa",0xfff3a0c7),
        new Accent("purple","Morado",0xffc1a8ff)
    };
    static String theme(String mode){return LIGHT.equals(mode)||DARK.equals(mode)?mode:SYSTEM;}
    static boolean dark(String mode,boolean systemDark){return DARK.equals(mode)||(SYSTEM.equals(theme(mode))&&systemDark);}
    static Accent accent(String id){for(Accent a:ACCENTS)if(a.id.equals(id))return a;return ACCENTS[0];}
    static int accentInk(boolean ignored){return ACCENT_INK;}
    static double channel(int v){double c=v/255.0;return c<=.04045?c/12.92:Math.pow((c+.055)/1.055,2.4);}
    static double luma(int c){return .2126*channel((c>>16)&255)+.7152*channel((c>>8)&255)+.0722*channel(c&255);}
    static double contrast(int a,int b){double x=luma(a),y=luma(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
}
