package io.github.nuanki.memepulse;

/** Pure state rules. UNKNOWN is not interpreted as NOT_ADDED. */
final class PackState {
    static boolean importableCount(int count){return count>=3&&count<=30;}
    enum Status { ABSENT, CHECKING, UNKNOWN, NOT_ADDED, ADDED }
    enum Action { ADD, MANAGE, INSTALL, CHECK }
    enum Target { NORMAL, BUSINESS, CHOOSE, NONE }
    final Status normal, business;
    PackState(Status normal, Status business) { this.normal=normal; this.business=business; }
    @Override public boolean equals(Object value){
        if(!(value instanceof PackState))return false;
        PackState s=(PackState)value;return normal==s.normal&&business==s.business;
    }
    @Override public int hashCode(){return normal.hashCode()*31+business.hashCode();}
    boolean added() { return normal==Status.ADDED || business==Status.ADDED; }
    boolean available() { return normal==Status.NOT_ADDED || business==Status.NOT_ADDED; }
    boolean uncertain() { return normal==Status.UNKNOWN || business==Status.UNKNOWN; }
    boolean checking() { return normal==Status.CHECKING || business==Status.CHECKING; }
    boolean absent() { return normal==Status.ABSENT && business==Status.ABSENT; }
    boolean bothPresent() { return normal!=Status.ABSENT && business!=Status.ABSENT; }
    Target target() {
        if (absent()) return Target.NONE;
        if (bothPresent()) return Target.CHOOSE;
        return normal!=Status.ABSENT?Target.NORMAL:Target.BUSINESS;
    }
    Action action() {
        if (added() || uncertain()) return Action.MANAGE;
        if (checking()) return Action.CHECK;
        if (available()) return bothPresent()?Action.MANAGE:Action.ADD;
        return Action.INSTALL;
    }
    boolean matches(int filter) {
        return filter==0 || (filter==1 && added()) || (filter==2 && !added() && (available() || absent()) && !uncertain() && !checking());
    }
}
