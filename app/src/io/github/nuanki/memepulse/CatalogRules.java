package io.github.nuanki.memepulse;

import java.util.*;
/** Deterministic catalogue rules, deliberately independent of Android and network. */
final class CatalogRules {
    static List<String> active(Collection<String> names,List<String> oldestFirst){
        TreeSet<String> all=new TreeSet<>(names);
        LinkedHashSet<String> temporary=new LinkedHashSet<>(oldestFirst);
        ArrayList<String> result=new ArrayList<>();
        for(String name:all)if(!temporary.contains(name))result.add(name);
        int need=Math.max(0,3-result.size());
        ArrayList<String> present=new ArrayList<>();
        for(String name:temporary)if(all.contains(name))present.add(name);
        result.addAll(present.subList(Math.max(0,present.size()-need),present.size()));
        if(result.size()>30)throw new IllegalArgumentException("Un paquete supera 30 stickers");
        return result;
    }
    static boolean safeId(String value){return value!=null&&value.matches("[a-zA-Z0-9_-]{1,80}");}
    static boolean safeStem(String value){return safeId(value);}
    static boolean sha(String value){return value!=null&&value.matches("[a-f0-9]{40}");}
}
