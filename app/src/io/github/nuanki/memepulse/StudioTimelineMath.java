package io.github.nuanki.memepulse;
final class StudioTimelineMath {
    static long clamp(long value,long min,long max){return Math.max(min,Math.min(max,value));}
    static long span(long length,long requested){return clamp(requested,Math.min(350,length),length);}
    static long offset(long length,long span,long requested){return clamp(requested,0,Math.max(0,length-span));}
    static long tick(long span,float width){double ideal=span/Math.max(1,width/60);for(long step:new long[]{50,100,200,500,1000,2000,5000,10000,15000,30000,60000,120000,300000,600000,1800000,3600000})if(step>=ideal)return step;return 3600000;}
}
