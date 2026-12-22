package io.github.nuanki.memepulse;
import static io.github.nuanki.memepulse.PackState.Status.*;
import static io.github.nuanki.memepulse.PackState.Action.*;

public class PackStateTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        check(!PackState.importableCount(0));
        check(!PackState.importableCount(1));
        check(!PackState.importableCount(2));
        check(PackState.importableCount(3));
        check(PackState.importableCount(30));
        check(!PackState.importableCount(31));
        check(new PackState(ABSENT,ABSENT).action()==INSTALL);
        check(new PackState(NOT_ADDED,ABSENT).action()==ADD);
        check(new PackState(ABSENT,NOT_ADDED).action()==ADD);
        check(new PackState(NOT_ADDED,NOT_ADDED).action()==MANAGE);
        check(new PackState(ADDED,NOT_ADDED).action()==MANAGE);
        check(new PackState(ADDED,ABSENT).matches(1));
        check(!new PackState(ADDED,NOT_ADDED).matches(2));
        check(new PackState(NOT_ADDED,ABSENT).matches(2));
        check(new PackState(UNKNOWN,ABSENT).action()==MANAGE);
        check(!new PackState(UNKNOWN,ABSENT).matches(2));
        check(new PackState(CHECKING,CHECKING).action()==CHECK);
        check(new PackState(ABSENT,ADDED).added());
        check(new PackState(ADDED,ABSENT).target()==PackState.Target.NORMAL);
        check(new PackState(ABSENT,ADDED).target()==PackState.Target.BUSINESS);
        check(new PackState(UNKNOWN,ABSENT).target()==PackState.Target.NORMAL);
        check(new PackState(ABSENT,UNKNOWN).target()==PackState.Target.BUSINESS);
        check(new PackState(ADDED,NOT_ADDED).target()==PackState.Target.CHOOSE);
        check(new PackState(ADDED,ADDED).target()==PackState.Target.CHOOSE);
        check(new PackState(ABSENT,ABSENT).target()==PackState.Target.NONE);
        check(new PackState(ADDED,ABSENT).equals(new PackState(ADDED,ABSENT)));
        check(!new PackState(ADDED,ABSENT).equals(new PackState(NOT_ADDED,ABSENT)));
        check(new PackState(UNKNOWN,ADDED).hashCode()==new PackState(UNKNOWN,ADDED).hashCode());
        System.out.println("PackState: 28 assertions passed");
    }
}
