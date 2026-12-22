package io.github.nuanki.memepulse;

/** Consistent dp-based geometry for compact phones, split screens and tablets. */
final class LayoutMetrics {
    static final int XS=4,SM=8,MD=12,LG=16,XL=24,CARD_PAD=16,TARGET=48;
    static int width(int screenWidthDp){return Math.min(680,screenWidthDp>0?screenWidthDp:360);}
    static int gutter(int width){return width>=600?XL:width<320?MD:LG;}
    static int previewColumns(int width){return width<280?2:width<360?3:4;}
    static int detailColumns(int width){return width>=600?4:width<340?2:3;}
    static boolean stackSegments(int width,float fontScale){return width<300||fontScale>1.4f;}
    static int tileDp(int width,int columns,boolean full){
        return (width-2*gutter(width)-(full?0:2*CARD_PAD)-(columns-1)*SM)/columns;
    }
}
