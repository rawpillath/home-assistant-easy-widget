package app.quickbar.mobile;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

/** Started directly by a real launcher tap. No Activity, command retries or durable queue. */
public final class WidgetActionService extends Service {
    private static final String CHANNEL="widget_command";
    private static final int NOTICE=9001;
    private static final long MAX_BEFORE_START_MS=1800;
    private final Handler main=new Handler(Looper.getMainLooper());
    private volatile boolean expired;
    private int pending,latestStart;
    // Keep the service alive for read-only position updates, without blocking a new STOP tap.
    private void finished(){
        if(--pending==0)stopSelfResult(latestStart);
    }

    @Override public IBinder onBind(Intent i){return null;}

    @Override public int onStartCommand(Intent i,int flags,int startId){
        latestStart=startId;
        long received=SystemClock.elapsedRealtime();
        NotificationManager nm=getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel(CHANNEL,getString(R.string.widget_sending),NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);
        nm.createNotificationChannel(channel);
        Notification n=new Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_manage).setContentTitle("Quick Bar")
            .setContentText(getString(R.string.widget_sending)).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_SECRET).setOngoing(true).build();
        if(Build.VERSION.SDK_INT>=34)startForeground(NOTICE,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE);
        else startForeground(NOTICE,n);

        int widget=WidgetTap.widgetId(i);
        String route=widget>0&&QuickWidget.TAP.equals(i.getAction())?i.getData().getLastPathSegment():null;
        WidgetTap.Command command=WidgetTap.decode("collection".equals(route)?i.getStringExtra(QuickWidget.COLLECTION_COMMAND):route);
        if(command==null||!QuickWidget.owns(this,widget)||QuickWidget.sorting(new Home(this),widget)){
            if(pending==0)stopSelfResult(latestStart);
            return START_NOT_STICKY;
        }
        pending++;
        QuickWidget.showActionStatus(this,widget,"…",R.string.widget_sending);
        Home.IO.execute(()->{
            boolean ok=false,following=false;
            try{
                if(!expired&&SystemClock.elapsedRealtime()-received<MAX_BEFORE_START_MS
                    &&QuickWidget.owns(this,widget)&&!QuickWidget.sorting(new Home(this),widget)
                    &&QuickWidget.sectionDevices(this,new Home(this),widget).stream().anyMatch(d->d.id().equals(command.id()))){
                    following=new Home(this).action(command.id(),command.position(),()->main.post(this::finished),()->!expired);
                    ok=true;
                }
            }catch(Exception ignored){}
            final boolean accepted=ok, follow=following;
            main.post(()->{
                try{
                    if(expired)return;
                    if(accepted)QuickWidget.redrawStates(this);
                    QuickWidget.showActionStatus(this,widget,accepted?"·":"!",accepted?R.string.widget_sent:R.string.widget_action_failed);
                }finally{if(!follow)finished();}
            });
        });
        return START_NOT_STICKY;
    }
    @Override public void onTimeout(int startId){expired=true;stopSelf();}
    @Override public void onTimeout(int startId,int fgsType){expired=true;stopSelf();}
    @Override public void onDestroy(){expired=true;stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}
