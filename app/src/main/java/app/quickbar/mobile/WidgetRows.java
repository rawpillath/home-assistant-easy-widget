package app.quickbar.mobile;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.ArrayList;
import java.util.List;

public final class WidgetRows extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent i){
        final Context c=getApplicationContext();
        return new RemoteViewsFactory(){
            List<Home.Device> rows=new ArrayList<>();
            public void onCreate(){onDataSetChanged();}
            public void onDataSetChanged(){
                Home h=new Home(c);
                List<WidgetSections.Section> pages=QuickWidget.sections(c,h);
                int ix=0;
                try{ix=Integer.parseInt(i.getData().getLastPathSegment());}catch(RuntimeException ignored){}
                rows=WidgetSections.devices(h.visible(),pages.get(WidgetSections.index(ix,pages.size())));
            }
            public void onDestroy(){rows=new ArrayList<>();}
            public int getCount(){return rows.size();}
            public int getViewTypeCount(){return 2;}
            public boolean hasStableIds(){return true;}
            public long getItemId(int pos){return pos>=0&&pos<rows.size()?WidgetPaging.rowId(rows.get(pos).id()):0;}
            public RemoteViews getLoadingView(){return null;}
            public RemoteViews getViewAt(int pos){
                if(pos<0||pos>=rows.size())return null;
                Home.Device e=rows.get(pos);
                RemoteViews v=QuickWidget.tile(c,e,false);
                QuickWidget.bindTile(c,v,e,0,true);
                return v;
            }
        };
    }
}
