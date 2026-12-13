package app.quickbar.mobile;

import android.content.Context;
import android.content.Intent;

final class WidgetTap {
    record Command(String id,Integer position) {}
    static String encode(String id,Integer position){return position==null?id:id+":"+position;}
    static Command decode(String raw){
        if(raw==null)return null;
        String[] parts=raw.split(":",-1);
        String id=parts[0];
        if(!Home.idSafe(id))return null;
        Integer position=null;
        if(parts.length==2&&parts[1].matches("-2|0|25|50|75|100"))position=Integer.valueOf(parts[1]);
        else if(parts.length!=1)return null;
        return Home.Device.widgetCommand(id,position)?new Command(id,position):null;
    }
    static boolean isCommand(String action){
        return QuickWidget.PAGE.equals(action)||QuickWidget.SORT_MODE.equals(action)||QuickWidget.SORT_ROW.equals(action);
    }
    static int widgetId(Intent i){
        if(i==null||i.getData()==null||!"quickbar-widget".equals(i.getData().getScheme()))return -1;
        try{return Integer.parseInt(i.getData().getAuthority());}catch(NumberFormatException e){return -1;}
    }
    static void dispatch(Context c,Intent i){
        final int widget=widgetId(i);
        if(!QuickWidget.owns(c,widget))return;
        String arg=i.getData().getLastPathSegment();
        if(arg==null)return;
        String action=i.getAction();
        if(QuickWidget.SORT_MODE.equals(action)){
            if("done".equals(arg)||"enter".equals(arg))QuickWidget.sortMode(c,widget,"enter".equals(arg));
        }else if(QuickWidget.SORT_ROW.equals(action)){
            String[] parts=arg.split(":",-1);
            if(parts.length==2&&Home.idSafe(parts[0])&&("1".equals(parts[1])||"-1".equals(parts[1])))
                QuickWidget.sortStep(c,widget,parts[0],Integer.parseInt(parts[1]));
        }else if(QuickWidget.PAGE.equals(action)&&("1".equals(arg)||"-1".equals(arg))){
            QuickWidget.page(c,widget,Integer.parseInt(arg));
        }
    }
}
