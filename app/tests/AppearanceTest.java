package io.github.nuanki.memepulse;
public class AppearanceTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    static double channel(int v){double c=v/255.0;return c<=.04045?c/12.92:Math.pow((c+.055)/1.055,2.4);}
    static double luma(int c){return .2126*channel((c>>16)&255)+.7152*channel((c>>8)&255)+.0722*channel(c&255);}
    static double contrast(int a,int b){double x=luma(a),y=luma(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    public static void main(String[] args){
        check(Appearance.dark("dark",false)); check(!Appearance.dark("light",true));
        check(Appearance.dark("system",true)); check(!Appearance.dark("system",false));
        check("system".equals(Appearance.theme("invalid")));
        check("blue".equals(Appearance.accent("invalid").id));
        for(Appearance.Accent a:Appearance.ACCENTS){
            check(contrast(a.light,Appearance.accentInk(false))>=4.5);
            check(contrast(a.dark,Appearance.accentInk(true))>=4.5);
        }
        System.out.println("Appearance: 22 assertions passed (16 accent contrast checks)");
    }
}
