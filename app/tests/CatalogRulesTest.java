package io.github.nuanki.memepulse;
import java.util.*;
public class CatalogRulesTest {
    static void check(boolean yes){if(!yes)throw new AssertionError();}
    static List<String> l(String...a){return Arrays.asList(a);}
    public static void main(String[] args){
        List<String> t=l("meme_02","meme_03");
        check(CatalogRules.active(l("meme_01","meme_02","meme_03"),t).equals(l("meme_01","meme_02","meme_03")));
        check(CatalogRules.active(l("meme_01","meme_02","meme_03","meme_04"),t).equals(l("meme_01","meme_04","meme_03")));
        check(CatalogRules.active(l("meme_01","meme_02","meme_03","meme_04","meme_05"),t).equals(l("meme_01","meme_04","meme_05")));
        check(CatalogRules.active(l("meme_01","meme_02"),t).equals(l("meme_01","meme_02")));
        check(CatalogRules.active(l("meme_01"),t).equals(l("meme_01")));
        check(CatalogRules.active(l("meme_04","meme_01"),Collections.emptyList()).equals(l("meme_01","meme_04")));
        check(!CatalogRules.safeId("../oops"));
        check(!CatalogRules.safeId("foo/bar"));
        check(CatalogRules.safeId("dragon-ball-z-vol-3"));
        ArrayList<String> large=new ArrayList<>();for(int i=0;i<31;i++)large.add("s"+i);
        try{CatalogRules.active(large,Collections.emptyList());throw new AssertionError();}catch(IllegalArgumentException expected){}
        System.out.println("CatalogRules: 10 assertions passed");
    }
}
