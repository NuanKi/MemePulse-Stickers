package io.github.nuanki.memepulse;
public class LayoutMetricsTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        for(int viewport:new int[]{240,280,320,360,411,600,680,1024}){
            int w=LayoutMetrics.width(viewport);
            check(w<=viewport);check(LayoutMetrics.tileDp(w,LayoutMetrics.previewColumns(w),false)>=LayoutMetrics.TARGET);
            check(LayoutMetrics.tileDp(w,LayoutMetrics.detailColumns(w),true)>=LayoutMetrics.TARGET);
        }
        check(LayoutMetrics.width(0)==360);check(LayoutMetrics.width(1024)==680);
        check(LayoutMetrics.stackSegments(411,1.6f));check(!LayoutMetrics.stackSegments(411,1f));
        check(LayoutMetrics.stackSegments(280,1f));
        System.out.println("LayoutMetrics: 29 assertions passed (8 viewport widths + large text)");
    }
}
