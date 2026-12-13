package app.quickbar.mobile;

import java.util.*;

final class DeviceOrder {
    static <T> List<T> arrange(List<T> alphabetical,List<T> saved){
        LinkedHashSet<T> available=new LinkedHashSet<>(alphabetical);
        ArrayList<T> result=new ArrayList<>(available.size());
        for(T k:saved){if(available.remove(k))result.add(k);}
        result.addAll(available);
        return result;
    }
    static <T> boolean step(List<T> order,T item,int direction){
        if(direction!=-1&&direction!=1)return false;
        int from=order.indexOf(item), to=from+direction;
        if(from<0||to<0||to>=order.size())return false;
        Collections.swap(order,from,to);return true;
    }
    static <T> boolean move(List<T> order,T item,int insertBefore){
        int from=order.indexOf(item);
        if(from<0||insertBefore<0||insertBefore>order.size())return false;
        int target=insertBefore>from?insertBefore-1:insertBefore;
        if(target==from)return false;
        order.remove(from);order.add(target,item);return true;
    }
}
