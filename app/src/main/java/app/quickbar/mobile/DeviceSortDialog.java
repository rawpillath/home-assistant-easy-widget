package app.quickbar.mobile;

import android.app.AlertDialog;
import android.content.ClipData;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import java.util.*;

// All drag operations edit a draft of device IDs, never the live device controls.
final class DeviceSortDialog {
    private final MainActivity a;
    private final ArrayList<String> order=new ArrayList<>();
    private final Map<String,Home.Device> devices=new HashMap<>();
    private final ScrollView sc;
    private final LinearLayout rows;
    private int edge=0;
    private final Runnable autoscroll=new Runnable(){public void run(){
        if(edge!=0){sc.scrollBy(0,edge*a.dp(12));sc.postDelayed(this,30);}
    }};
    private View marker;

    DeviceSortDialog(MainActivity a,List<Home.Device> list){
        this.a=a;
        for(Home.Device e:list){order.add(e.id());devices.put(e.id(),e);}
        sc=new ScrollView(a);sc.setFillViewport(false);rows=a.linear(false);
        rows.setPadding(a.dp(12),0,a.dp(12),0);sc.addView(rows);
        rows.setOnDragListener(this::drag);
        render();
    }

    private boolean drag(View v,DragEvent e){
        if(!(e.getLocalState() instanceof String))return false;
        String id=(String)e.getLocalState();
        if(!devices.containsKey(id))return false;
        switch(e.getAction()){
            case DragEvent.ACTION_DRAG_STARTED:return true;
            case DragEvent.ACTION_DRAG_LOCATION:{
                float y=e.getY()-sc.getScrollY();
                int direction=y<a.dp(36)?-1:y>sc.getHeight()-a.dp(36)?1:0;
                if(direction!=edge){
                    edge=direction;sc.removeCallbacks(autoscroll);if(edge!=0)sc.post(autoscroll);
                }
                int at=slot(e.getY());
                View next=at<rows.getChildCount()?rows.getChildAt(at):null;
                if(next!=marker){clearMarker();marker=next;if(marker!=null)marker.setBackgroundColor(0x4435ad91);}
                return true;
            }
            case DragEvent.ACTION_DROP:{
                int index=slot(e.getY());stop();clearMarker();
                if(DeviceOrder.move(order,id,index))rows.post(this::render);
                return true;
            }
            case DragEvent.ACTION_DRAG_EXITED:
            case DragEvent.ACTION_DRAG_ENDED:stop();clearMarker();return true;
            default:return true;
        }
    }

    private int slot(float y){
        for(int i=0;i<rows.getChildCount();i++){
            View child=rows.getChildAt(i);
            if(y<(child.getTop()+child.getBottom())/2f)return i;
        }
        return rows.getChildCount();
    }
    private void stop(){edge=0;sc.removeCallbacks(autoscroll);sc.requestDisallowInterceptTouchEvent(false);}
    private void clearMarker(){if(marker!=null)marker.setBackgroundColor(Color.TRANSPARENT);marker=null;}
    private void render(){
        rows.removeAllViews();
        for(String id:order){
            LinearLayout row=a.linear(true);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView grip=a.control("⠿",Home.OFF,()->moveMenu(id));
            grip.setContentDescription(a.extra(0)+": "+devices.get(id).name());
            grip.setOnLongClickListener(view->{
                sc.requestDisallowInterceptTouchEvent(true);
                boolean started=view.startDragAndDrop(ClipData.newPlainText("Quick Bar",""),
                    new View.DragShadowBuilder(row),id,0);
                if(!started)sc.requestDisallowInterceptTouchEvent(false);
                return started;
            });
            row.addView(grip,new LinearLayout.LayoutParams(a.dp(44),a.dp(42)));
            TextView label=a.title(devices.get(id).name(),15);
            label.setPadding(a.dp(10),0,a.dp(4),0);label.setGravity(Gravity.CENTER_VERTICAL);
            label.setSingleLine(true);label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(label,new LinearLayout.LayoutParams(0,-1,1));
            for(int step:new int[]{-1,1}){
                TextView arrow=a.control(step<0?"↑":"↓",Home.OFF,()->{
                    if(DeviceOrder.step(order,id,step))render();
                });
                arrow.setContentDescription(a.s(step<0?16:17)+": "+devices.get(id).name());
                int next=order.indexOf(id)+step;
                arrow.setEnabled(next>=0&&next<order.size());
                arrow.setAlpha(arrow.isEnabled()?1f:.38f);
                LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(a.dp(42),a.dp(42));
                ap.leftMargin=a.dp(2);row.addView(arrow,ap);
            }
            a.add(rows,row,51);
        }
    }
    private void moveMenu(String id){
        new AlertDialog.Builder(a).setTitle(devices.get(id).name()).setItems(
            new String[]{a.extra(2),a.s(16),a.s(17)},(dialog,k)->{
                int from=order.indexOf(id);
                int target=k==0?0:k==1?from-1:from+2;
                if(DeviceOrder.move(order,id,target)){render();if(k==0)sc.scrollTo(0,0);}
            }).setNegativeButton(a.s(13),null).show();
    }
    void show(){
        if(order.size()<2){Toast.makeText(a,a.extra(4),Toast.LENGTH_SHORT).show();return;}
        LinearLayout panel=a.linear(false);panel.setPadding(a.dp(5),0,a.dp(5),0);
        TextView hint=a.title(a.extra(1),14);hint.setPadding(a.dp(12),a.dp(5),a.dp(12),0);
        a.add(panel,hint,54);
        int height=Math.max(a.dp(112),a.getResources().getDisplayMetrics().heightPixels/2);
        panel.addView(sc,new LinearLayout.LayoutParams(-1,Math.min(height,a.dp(order.size()*59))));
        AlertDialog diag=new AlertDialog.Builder(a).setTitle(a.extra(0)).setView(panel)
            .setNegativeButton(a.s(13),null)
            .setPositiveButton(a.extra(3),(dialog,which)->{
                if(a.home.order(order)){QuickWidget.resetOrder(a);a.screen();}
            }).create();
        diag.setOnDismissListener(d->{stop();clearMarker();sc.requestDisallowInterceptTouchEvent(false);});
        diag.show();
    }
}
