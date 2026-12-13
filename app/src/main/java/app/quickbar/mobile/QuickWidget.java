package app.quickbar.mobile;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.os.SystemClock;
import android.widget.RemoteViews;
import java.util.List;

public final class QuickWidget extends AppWidgetProvider {
    static final String TAP="app.quickbar.mobile.SERVICE_TAP", PAGE="app.quickbar.mobile.DIRECT_PAGE";
    static final String SORT_MODE="app.quickbar.mobile.DIRECT_SORT", SORT_ROW="app.quickbar.mobile.DIRECT_SORT_ROW";
    @Override public void onReceive(Context c,Intent i){
        if(WidgetTap.isCommand(i.getAction())){WidgetTap.dispatch(c,i);return;}
        super.onReceive(c,i);
        if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) update(c);
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){
        for(int id:ids)render(c,m,id);
        Home h=new Home(c);if(!h.ready()||h.demo())return;
        PendingResult result=goAsync();long started=SystemClock.elapsedRealtime();
        Home.IO.execute(()->{try{
            if(SystemClock.elapsedRealtime()-started<1200){h.refresh();redrawStates(c);}
        }catch(Exception ignored){}finally{result.finish();}});
    }
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle o){render(c,m,id);}
    @Override public void onDeleted(Context c,int[] ids){
        Home h=new Home(c);for(int id:ids)h.p.edit().remove("page_"+id).remove("sorting_"+id).remove("section_"+id).apply();
    }
    static boolean horizontal(Home h,Bundle size){
        int w=size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,115), height=size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,150);
        return w>=165&&(height<110||h.p.getBoolean("horizontal",false));
    }
    static int[] ids(Context c,AppWidgetManager m){return m.getAppWidgetIds(new ComponentName(c,QuickWidget.class));}
    static boolean owns(Context c,int id){
        if(id<=0)return false;
        for(int own:ids(c,AppWidgetManager.getInstance(c)))if(own==id)return true;
        return false;
    }
    static void update(Context c){
        AppWidgetManager m=AppWidgetManager.getInstance(c);for(int id:ids(c,m))render(c,m,id);
    }
    static void resetOrder(Context c){
        Home h=new Home(c);android.content.SharedPreferences.Editor pref=h.p.edit();
        AppWidgetManager m=AppWidgetManager.getInstance(c);
        for(int id:ids(c,m))pref.remove("page_"+id);
        pref.apply();update(c);
    }
    static boolean sorting(Home h,int id) {return h.p.getBoolean("sorting_"+id,false);}
    static void sortMode(Context c,int id,boolean enter){
        Home h=new Home(c);if(!h.ready()||enter&&h.visible().size()<2)return;
        if(sorting(h,id)==enter)return;
        h.p.edit().putBoolean("sorting_"+id,enter).remove("page_"+id).apply();
        if(enter)render(c,AppWidgetManager.getInstance(c),id); else resetOrder(c);
    }
    static void sortStep(Context c,int widget,String id,int step){
        Home h=new Home(c);if(!sorting(h,widget))return;
        java.util.ArrayList<String> order=new java.util.ArrayList<>();
        for(Home.Device e:h.visible())order.add(e.id());
        if(DeviceOrder.step(order,id,step)&&h.order(order))update(c);
    }
    static List<WidgetSections.Section> sections(Context c,Home h){
        return WidgetSections.decode(h.p.getString("widget_sections",""),c.getString(R.string.all_devices));
    }
    static int sectionIndex(Home h,int id,int count){return WidgetSections.index(h.p.getInt("section_"+id,0),count);}
    static List<Home.Device> sectionDevices(Context c,Home h,int id){
        List<WidgetSections.Section> sections=sections(c,h);
        return WidgetSections.devices(h.visible(),sections.get(sectionIndex(h,id,sections.size())));
    }
    static void resetSections(Context c){
        Home h=new Home(c);SharedPreferences.Editor editor=h.p.edit();
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        for(int id:ids(c,manager))editor.remove("section_"+id).remove("page_"+id);
        editor.apply();update(c);
    }
    static boolean scroll(Home h,Bundle size,boolean sort){
        return !sort&&!horizontal(h,size)&&!h.p.getBoolean("widget_direct_only",false);
    }
    static void redrawStates(Context c){update(c);}
    static void showActionStatus(Context c,int id,String symbol,int label){
        if(!owns(c,id)||sorting(new Home(c),id))return;
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        boolean wide=horizontal(new Home(c),manager.getAppWidgetOptions(id));
        RemoteViews update=new RemoteViews(c.getPackageName(),wide?R.layout.widget_wide:R.layout.widget);
        update.setTextViewText(R.id.widgetStatus,symbol);
        update.setContentDescription(R.id.widgetStatus,c.getString(label));
        manager.partiallyUpdateAppWidget(id,update);
    }
    static PendingIntent intent(Context c,int widget,String kind,String arg){
        Uri data=new Uri.Builder().scheme("quickbar-widget").authority(Integer.toString(widget)).appendPath(arg).build();
        final int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
        if(TAP.equals(kind)){
            Intent service=new Intent(c,WidgetActionService.class).setAction(kind).setData(data);
            return PendingIntent.getForegroundService(c,widget,service,flags);
        }
        Intent i=new Intent(c,QuickWidget.class).setAction(kind).setData(data);
        return PendingIntent.getBroadcast(c,widget,i,flags);
    }
    static PendingIntent collectionIntent(Context c,int widget){
        Uri route=new Uri.Builder().scheme("quickbar-widget").authority(Integer.toString(widget)).appendPath("collection").build();
        Intent service=new Intent(c,WidgetActionService.class).setAction(TAP).setData(route);
        int flags=PendingIntent.FLAG_UPDATE_CURRENT;
        if(Build.VERSION.SDK_INT>=31)flags|=PendingIntent.FLAG_MUTABLE;
        return PendingIntent.getForegroundService(c,widget,service,flags);
    }
    static int limit(Bundle size,boolean wide){
        return wide?WidgetPaging.limit(size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,115))
            :WidgetPaging.verticalLimit(size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,150));
    }
    static void page(Context c,int id,int delta){
        if(delta!=1&&delta!=-1)return;
        AppWidgetManager m=AppWidgetManager.getInstance(c);Home h=new Home(c);
        Bundle size=m.getAppWidgetOptions(id);
        boolean sort=sorting(h,id),wide=!sort&&horizontal(h,size);
        boolean scroll=scroll(h,size,sort);
        List<WidgetSections.Section> sections=sections(c,h);
        int section=sort?0:sectionIndex(h,id,sections.size());
        int total=sort?h.visible().size():sectionDevices(c,h,id).size();
        int quota=limit(size,wide);
        int last=scroll?0:WidgetPaging.last(total,quota);
        int page=scroll?0:WidgetPaging.clamp(h.p.getInt("page_"+id,0),total,quota);
        int next=page+delta;
        if(!sort&&next>last&&section+1<sections.size()){
            section++;next=0;
        }else if(!sort&&next<0&&section>0){
            section--;next=scroll?0:WidgetPaging.last(WidgetSections.devices(h.visible(),sections.get(section)).size(),quota);
        }else next=Math.max(0,Math.min(last,next));
        h.p.edit().putInt("page_"+id,next).putInt("section_"+id,section).apply();
        render(c,m,id);
    }
    static RemoteViews tile(Context c,Home.Device e,boolean horizontal){
        int layout=e.cover()?(horizontal?R.layout.widget_cover_wide:R.layout.widget_cover)
            :(horizontal?R.layout.widget_horizontal_tile:R.layout.widget_tile);
        RemoteViews child=new RemoteViews(c.getPackageName(),layout);
        child.setTextViewText(R.id.widgetTile,e.label());
        if(e.cover()){
            int fill=e.fill();
            child.setViewVisibility(R.id.tileLevel,fill<0?android.view.View.GONE:android.view.View.VISIBLE);
            child.setProgressBar(R.id.tileLevel,100,Math.max(0,fill),false);
        } else {
            child.setImageViewResource(R.id.tileBackground,e.lit()?R.drawable.tile_on:R.drawable.tile_off);
        }
        child.setTextColor(R.id.widgetTile,!e.cover()&&e.lit()?0xff132c2c:e.usable()?0xfff0f3ff:0xff9ca5bc);
        return child;
    }
    static final String COLLECTION_COMMAND="app.quickbar.mobile.WIDGET_COMMAND";
    static void bindCommand(Context c,RemoteViews v,int view,int widget,String raw,boolean collection){
        if(collection)v.setOnClickFillInIntent(view,new Intent().putExtra(COLLECTION_COMMAND,raw));
        else if(raw!=null)v.setOnClickPendingIntent(view,intent(c,widget,TAP,raw));
    }
    static void bindTile(Context c,RemoteViews v,Home.Device e,int widget,boolean collection){
        if(!e.cover()){
            bindCommand(c,v,R.id.widgetTile,widget,e.usable()?WidgetTap.encode(e.id(),null):null,collection);
            if(collection)bindCommand(c,v,R.id.tileFrame,widget,e.usable()?WidgetTap.encode(e.id(),null):null,true);
            return;
        }
        String fill=e.fill()<0?"":(" · "+e.fill()+"%");
        boolean stop=e.usable()&&e.coverService(Home.STOP)!=null;
        v.setTextViewText(R.id.widgetTile,e.name()+(stop?" ■":"")+fill);
        v.setContentDescription(R.id.widgetTile,e.name()+(stop?", "+c.getString(R.string.cover_stop):""));
        bindCommand(c,v,R.id.widgetTile,widget,stop?WidgetTap.encode(e.id(),Home.STOP):null,collection);
        for(int position:new int[]{0,100}){
            int view=position==100?R.id.coverOpen:R.id.coverClose;
            String label=c.getString(position==100?R.string.cover_open:R.string.cover_close);
            v.setContentDescription(view,label+": "+e.name());
            boolean enabled=e.usable()&&e.coverService(position)!=null;
            v.setTextColor(view,enabled?0xfff0f3ff:0xff748091);
            bindCommand(c,v,view,widget,enabled?WidgetTap.encode(e.id(),position):null,collection);
        }
        boolean presets=e.usable()&&e.coverService(50)!=null;
        v.setViewVisibility(R.id.coverPresets,presets?android.view.View.VISIBLE:android.view.View.INVISIBLE);
        int[] controls={R.id.cover25,R.id.cover50,R.id.cover75};
        for(int x=0;x<controls.length;x++){
            int closed=(x+1)*25;
            v.setContentDescription(controls[x],e.name()+": "+c.getString(R.string.cover_closed_share,closed));
            bindCommand(c,v,controls[x],widget,presets?WidgetTap.encode(e.id(),Home.Device.targetFromFill(closed)):null,collection);
        }
    }
    static RemoteViews sortRow(Context c,Home.Device e,int index,int count,int widget){
        RemoteViews row=new RemoteViews(c.getPackageName(),R.layout.widget_sort_row);
        row.setTextViewText(R.id.sortName,e.name());
        for(int step:new int[]{-1,1}){
            int id=step==-1?R.id.sortUp:R.id.sortDown;
            row.setContentDescription(id,c.getString(step==-1?R.string.move_up:R.string.move_down)+" "+e.name());
            if(index+step>=0&&index+step<count)row.setOnClickPendingIntent(id,intent(c,widget,SORT_ROW,e.id()+":"+step));
            else row.setTextColor(id,0xff748091);
        }
        return row;
    }
    static void render(Context c,AppWidgetManager m,int id){
        Home h=new Home(c);Bundle size=m.getAppWidgetOptions(id);boolean sort=sorting(h,id),wide=!sort&&horizontal(h,size);
        RemoteViews v=new RemoteViews(c.getPackageName(),wide?R.layout.widget_wide:R.layout.widget);
        List<WidgetSections.Section> groups=sections(c,h);
        int section=sectionIndex(h,id,groups.size());
        boolean scroll=scroll(h,size,sort);
        List<Home.Device> devices=sort?h.visible():WidgetSections.devices(h.visible(),groups.get(section));
        if(h.p.getBoolean("opaque",false))v.setInt(R.id.widgetRoot,"setBackgroundColor",0xff192339);
        Intent open=new Intent(c,MainActivity.class);
        v.setOnClickPendingIntent(R.id.widgetHeader,PendingIntent.getActivity(c,id,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
        String title=sort?"↕":h.ready()?groups.get(section).title():"Setup ↗";
        if(h.visible().size()>1||sort){
            v.setOnClickPendingIntent(R.id.sortToggle,intent(c,id,SORT_MODE,sort?"done":"enter"));
            v.setContentDescription(R.id.sortToggle,c.getString(sort?R.string.finish_sort:R.string.sort_devices));
            if(sort)v.setTextViewText(R.id.sortToggle,"✓");
        }else v.setViewVisibility(R.id.sortToggle,android.view.View.GONE);
        int quota=limit(size,wide);
        int page=scroll?0:WidgetPaging.clamp(h.p.getInt("page_"+id,0),devices.size(),quota);
        int last=scroll?0:WidgetPaging.last(devices.size(),quota);
        v.setTextViewText(R.id.widgetHeader,last>0?title+" "+(page+1)+"/"+(last+1):title);
        boolean prev=page>0||!sort&&section>0,next=page<last||!sort&&section+1<groups.size();
        v.setViewVisibility(R.id.prevPage,prev?android.view.View.VISIBLE:android.view.View.GONE);
        v.setViewVisibility(R.id.nextPage,next?android.view.View.VISIBLE:android.view.View.GONE);
        if(prev)v.setOnClickPendingIntent(R.id.prevPage,intent(c,id,PAGE,"-1"));
        if(next)v.setOnClickPendingIntent(R.id.nextPage,intent(c,id,PAGE,"1"));
        v.setViewVisibility(R.id.deviceList,scroll?android.view.View.VISIBLE:android.view.View.GONE);
        v.setViewVisibility(R.id.widgetTiles,scroll?android.view.View.GONE:android.view.View.VISIBLE);
        if(scroll){
            Uri adapter=new Uri.Builder().scheme("quickbar-rows").authority(Integer.toString(id)).appendPath(Integer.toString(section)).build();
            v.setRemoteAdapter(R.id.deviceList,new Intent(c,WidgetRows.class).setData(adapter));
            v.setPendingIntentTemplate(R.id.deviceList,collectionIntent(c,id));
        }else{
            v.removeAllViews(R.id.widgetTiles);
            for(int pos=page*quota;pos<Math.min((page+1)*quota,devices.size());pos++){
                Home.Device e=devices.get(pos);
                RemoteViews child=sort?sortRow(c,e,pos,devices.size(),id):tile(c,e,wide);
                if(!sort)bindTile(c,child,e,id,false);
                v.addView(R.id.widgetTiles,child);
            }
        }
        m.updateAppWidget(id,v);
        if(scroll)m.notifyAppWidgetViewDataChanged(id,R.id.deviceList);
    }
}
