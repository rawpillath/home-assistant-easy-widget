package app.quickbar.mobile;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class MainActivity extends Activity {
    Home home; LinearLayout stage; boolean busy=false,form=false,coverDragging=false;
    ScrollView currentScroll;
    int appSection,appPageCount=1;
    boolean swipeArmed;
    float swipeX,swipeY;
    final ArrayList<View> sliderZones=new ArrayList<>();
    String pick(String de,String en){return home.p.getInt("lang",0)==1?de:en;}
    Handler timer=new Handler(Looper.getMainLooper());
    final Runnable tick=new Runnable(){public void run(){
        if(!form&&!busy&&!coverDragging&&home.ready()&&!home.demo())task(false,()->home.refresh());
        timer.postDelayed(this,12000);
    }};
    final String[] langs={"English","Deutsch","Türkçe","العربية","Русский"};
    final String[][] labels={
        {"Quick Bar","Connect","Demo","Settings","Devices","","","Add widget","Account","Refresh","No devices selected","Address or local IP","Long-lived access token","Back","Connection failed","Sign out","Higher","Lower"},
        {"Quick Bar","Verbinden","Demo","Einstellungen","Geräte","","","Widget hinzufügen","Konto","Aktualisieren","Keine Geräte ausgewählt","Adresse oder lokale IP","Langlebiger Zugriffstoken","Zurück","Verbindung fehlgeschlagen","Abmelden","Hoch","Runter"},
        {"Quick Bar","Bağlan","Demo","Ayarlar","Cihazlar","","","Widget ekle","Hesap","Yenile","Cihaz seçilmedi","Adres veya yerel IP","Uzun ömürlü erişim anahtarı","Geri","Bağlantı başarısız","Çıkış","Yukarı","Aşağı"},
        {"Quick Bar","اتصال","تجربة","الإعدادات","الأجهزة","","","إضافة أداة","الحساب","تحديث","لا توجد أجهزة محددة","العنوان أو IP المحلي","رمز الوصول طويل الأجل","رجوع","فشل الاتصال","تسجيل الخروج","أعلى","أسفل"},
        {"Quick Bar","Подключить","Демо","Настройки","Устройства","","","Добавить виджет","Аккаунт","Обновить","Устройства не выбраны","Адрес или локальный IP","Долгосрочный токен доступа","Назад","Ошибка подключения","Выйти","Выше","Ниже"}
    };
    final String[][] sortLabels={
        {"Sort devices","Hold ⠿ and drag, or move with ↑ and ↓.","Move to top","Save","Select at least two devices first."},
        {"Geräte sortieren","⠿ festhalten und ziehen oder mit ↑ und ↓ verschieben.","Ganz nach oben","Speichern","Wähle zuerst mindestens zwei Geräte aus."},
        {"Cihazları sırala","⠿ simgesini sürükle veya ↑ ve ↓ ile taşı.","En üste taşı","Kaydet","Önce en az iki cihaz seç."},
        {"ترتيب الأجهزة","اسحب ⠿ أو استخدم ↑ و ↓.","نقل إلى الأعلى","حفظ","اختر جهازين على الأقل أولًا."},
        {"Сортировка устройств","Перетащите ⠿ или используйте ↑ и ↓.","В начало","Сохранить","Сначала выберите хотя бы два устройства."}
    };
    String extra(int n){return sortLabels[home.p.getInt("lang",0)][n];}
    String s(int n){return labels[home.p.getInt("lang",0)][n];}
    @Override public void onCreate(Bundle b){
        super.onCreate(b); home=new Home(this);
        if(home.p.contains("horizontal")||home.p.contains("opaque"))
            home.p.edit().remove("horizontal").remove("opaque").apply();
        if(!home.p.contains("lang"))new AlertDialog.Builder(this).setTitle("Choose your language").setCancelable(false).setItems(langs,(a,i)->{home.p.edit().putInt("lang",i).apply();screen();}).show();
        screen();
    }
    final SharedPreferences.OnSharedPreferenceChangeListener stateListener=(prefs,key)->{
        if("states".equals(key)&&!form&&!busy&&!coverDragging&&!swipeArmed)screen();
    };
    @Override protected void onResume(){super.onResume();home.p.registerOnSharedPreferenceChangeListener(stateListener);timer.post(tick);}
    @Override protected void onPause(){home.p.unregisterOnSharedPreferenceChangeListener(stateListener);super.onPause();timer.removeCallbacks(tick);}
    int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    GradientDrawable bg(int color,int r){GradientDrawable x=new GradientDrawable();x.setColor(color);x.setCornerRadius(dp(r));return x;}
    LinearLayout linear(boolean h){LinearLayout l=new LinearLayout(this);l.setOrientation(h?0:1);return l;}
    TextView title(String text,int size){TextView v=new TextView(this);v.setText(text);v.setTextColor(0xfff1f3ff);v.setTextSize(size);return v;}
    TextView control(String name,int color,Runnable r){
        TextView v=title(name,15);v.setTypeface(null,Typeface.BOLD);v.setGravity(Gravity.CENTER);v.setPadding(dp(9),0,dp(9),0);
        v.setBackground(bg(color,13));v.setTextColor(color==Home.MINT?0xff152e28:0xfff0f3ff);
        v.setClickable(true);v.setFocusable(true);
        v.setOnClickListener(x->r.run());return v;
    }
    void add(LinearLayout l,View v,int h){ LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(h));p.bottomMargin=dp(8);l.addView(v,p);}
    void showPage(int next){
        int target=WidgetSections.index(next,appPageCount);
        if(appSection==target)return;
        appSection=target;
        if(currentScroll!=null)currentScroll.scrollTo(0,0);
        screen();
    }
    boolean startsOnSlider(float x,float y){
        int[] loc=new int[2];
        for(View slider:sliderZones)if(slider.isShown()){
            slider.getLocationOnScreen(loc);
            if(x>=loc[0]&&x<loc[0]+slider.getWidth()&&y>=loc[1]&&y<loc[1]+slider.getHeight())return true;
        }
        return false;
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN -> {
                swipeX=event.getRawX();swipeY=event.getRawY();
                swipeArmed=!form&&!coverDragging&&appPageCount>1&&!startsOnSlider(swipeX,swipeY);
            }
            case MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_POINTER_DOWN,MotionEvent.ACTION_POINTER_UP -> swipeArmed=false;
            case MotionEvent.ACTION_UP -> {
                boolean armed=swipeArmed;swipeArmed=false;
                int step=armed?WidgetPaging.swipeStep(event.getRawX()-swipeX,event.getRawY()-swipeY,dp(54)):0;
                if(step!=0){
                    MotionEvent cancel=MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    try{super.dispatchTouchEvent(cancel);}finally{cancel.recycle();}
                    showPage(appSection+step);
                    return true;
                }
            }
        }
        return super.dispatchTouchEvent(event);
    }
    void screen(){
        if(isFinishing()||isDestroyed())return;
        sliderZones.clear();
        int previousY=currentScroll==null?0:currentScroll.getScrollY();
        form=!home.ready(); ScrollView scroll=new ScrollView(this);currentScroll=scroll;
        if(!form&&previousY>0)scroll.post(()->{if(currentScroll==scroll)scroll.scrollTo(0,previousY);});
        // Keep controls clear of system bars on edge-to-edge Android versions.
        scroll.setOnApplyWindowInsetsListener((view,in)->{view.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());return in;});
        stage=linear(false);stage.setPadding(dp(20),dp(17),dp(20),dp(24));scroll.addView(stage);setContentView(scroll);
        TextView t=title("Fi   "+s(0),25);t.setTypeface(null,Typeface.BOLD);add(stage,t,43);
        if(form){appPageCount=1;showLogin();return;}
        add(stage,title(home.demo()?"DEMO · No connection":"Home Assistant",13),26);
        LinearLayout row=linear(true);
        row.addView(control(s(3),Home.OFF,this::menu),new LinearLayout.LayoutParams(0,-1,1));
        row.addView(control(s(9),Home.OFF,()->task(true,()->home.refresh())),new LinearLayout.LayoutParams(0,-1,1));
        add(stage,row,45);
        add(stage,control("↕  "+extra(0),Home.OFF,()->new DeviceSortDialog(this,home.visible()).show()),43);
        List<WidgetSections.Section> pages=QuickWidget.sections(this,home);
        appPageCount=pages.size();
        appSection=WidgetSections.index(appSection,appPageCount);
        LinearLayout pageRow=linear(true);
        TextView heading=title(pages.get(appSection).title()+(pages.size()>1?"  ▾":""),13);
        heading.setTextColor(Home.MINT);heading.setTypeface(null,Typeface.BOLD);
        heading.setGravity(Gravity.CENTER_VERTICAL);heading.setPadding(dp(6),0,dp(6),0);
        heading.setSingleLine(true);heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if(Build.VERSION.SDK_INT>=28)heading.setAccessibilityHeading(true);
        if(pages.size()>1)heading.setOnClickListener(v->{
            List<WidgetSections.Section> sections=QuickWidget.sections(this,home);
            String[] names=new String[sections.size()];for(int idx=0;idx<names.length;idx++)names[idx]=sections.get(idx).title();
            new AlertDialog.Builder(this).setTitle(pick("Seite auswählen","Choose page")).setItems(names,(d,which)->{
                showPage(which);
            }).show();
        });
        if(appSection>0){
            TextView previous=control("⟵",Home.OFF,()->showPage(appSection-1));
            previous.setContentDescription(getString(R.string.prev_page));
            pageRow.addView(previous,new LinearLayout.LayoutParams(dp(54),-1));
        }
        pageRow.addView(heading,new LinearLayout.LayoutParams(0,-1,1));
        if(appSection+1<appPageCount){
            TextView next=control("⟶",Home.OFF,()->showPage(appSection+1));
            next.setContentDescription(getString(R.string.next_page));
            pageRow.addView(next,new LinearLayout.LayoutParams(dp(54),-1));
        }
        TextView addPage=control("+",Home.OFF,()->{
            List<WidgetSections.Section> sections=QuickWidget.sections(this,home);
            if(sections.size()<WidgetSections.MAX)editPage(sections.size(),sections);
        });
        addPage.setContentDescription(pick("Seite hinzufügen","Add page"));
        pageRow.addView(addPage,new LinearLayout.LayoutParams(dp(42),-1));
        add(stage,pageRow,42);
        List<Home.Device> ds=WidgetSections.devices(home.visible(),pages.get(appSection));
        if(ds.isEmpty())add(stage,title(s(10),16),55);
        for(Home.Device e:ds){
            View tile=e.cover()?coverTile(e):control(e.label(),e.lit()?Home.MINT:Home.OFF,()->{
                if(e.usable()&&!busy)task(true,()->home.action(e.id(),null));
            });
            tile.setEnabled(e.usable());
            if(!e.usable())tile.setAlpha(.5f);
            add(stage,tile,51);
        }
    }
    void showLogin(){
        EditText url=new EditText(this),token=new EditText(this);url.setHint(s(11));url.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        token.setHint(s(12));token.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        add(stage,url,55);add(stage,token,55);
        add(stage,title("HTTPS · HTTP: local IP only (192.168.x.x:8123)",13),36);
        add(stage,control(s(1),Home.MINT,()->{String u=url.getText().toString(),k=token.getText().toString(); task(true,()->home.login(u,k));}),49);
        add(stage,control(s(2),Home.OFF,()->task(true,()->home.seedDemo())),49);
        add(stage,control(s(12)+"  ?",Home.OFF,()->new AlertDialog.Builder(this).setTitle(s(12)).setMessage("Home Assistant → Profile → Security → Long-lived access tokens.").setPositiveButton("OK",null).show()),45);
        add(stage,control("Language",Home.OFF,()->language()),45);
        add(stage,control(privacyLabel(),Home.OFF,this::privacy),45);
    }
    String privacyLabel(){return home.p.getInt("lang",0)==1?"Datenschutz":"Privacy";}
    void privacy(){
        boolean de=home.p.getInt("lang",0)==1;
        String note=de
            ?"Quick Bar verbindet sich direkt mit dem Home-Assistant-Server, den du angibst. Dein Zugriffstoken ist auf diesem Gerät mit Android Keystore verschlüsselt und wird für die Anmeldung an diesen Server gesendet. Gerätestatus und Einstellungen speichert die App lokal und teilt sie mit dem Widget auf demselben Gerät. Die App enthält keine Werbung oder Nutzungsanalyse. Der Demo-Modus braucht keinen Server. Unter Einstellungen → Konto → Abmelden löschst du die gespeicherte Anmeldung und Gerätedaten."
            :"Quick Bar connects directly to the Home Assistant server you choose. Your access token is encrypted using Android Keystore and sent to that server for authentication. Device state and preferences are stored locally and shared with the widget on this device. The app has no analytics or ads. Demo mode does not need a server. Settings → Account → Sign out clears saved sign-in and device data.";
        new AlertDialog.Builder(this).setTitle(privacyLabel()).setMessage(note).setPositiveButton("OK",null).show();
    }
    void language(){new AlertDialog.Builder(this).setTitle("Language").setItems(langs,(d,i)->{home.p.edit().putInt("lang",i).apply();screen();}).show();}
    View coverTile(Home.Device e){
        if(!e.usable()||e.coverService(50)==null){
            LinearLayout row=linear(true);row.setBackground(bg(Home.OFF,13));
            TextView label=title(e.label(),13);label.setGravity(Gravity.CENTER);label.setMaxLines(2);
            row.addView(label,new LinearLayout.LayoutParams(0,-1,1));
            if(!e.usable())return row;
            if(e.coverService(Home.STOP)!=null)label.setOnClickListener(v->task(true,()->home.action(e.id(),Home.STOP)));
            for(int position:new int[]{100,0}){
                if(e.coverService(position)==null)continue;
                TextView arrow=control(position==100?"↑":"↓",Home.OFF,()->task(true,()->home.action(e.id(),position)));
                arrow.setContentDescription(s(position==100?16:17)+": "+e.name());
                row.addView(arrow,position==100?0:row.getChildCount(),new LinearLayout.LayoutParams(dp(42),-1));
            }
            return row;
        }
        FrameLayout tile=new FrameLayout(this);
        tile.setBackground(bg(Home.OFF,13));tile.setClipToOutline(true);
        SeekBar seek=new SeekBar(this);
        seek.setMax(100);
        seek.setPadding(0,0,0,0);
        // Keep the fill physically left-to-right, like the Windows control.
        seek.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        GradientDrawable green=bg(0xff3d8978,13);
        ClipDrawable progress=new ClipDrawable(green,Gravity.LEFT,ClipDrawable.HORIZONTAL);
        LayerDrawable track=new LayerDrawable(new Drawable[]{new ColorDrawable(Color.TRANSPARENT),progress});
        track.setId(0,android.R.id.background);track.setId(1,android.R.id.progress);
        seek.setThumb(new ColorDrawable(Color.TRANSPARENT){@Override public int getIntrinsicWidth(){return 0;} @Override public int getIntrinsicHeight(){return 0;}});
        seek.setSplitTrack(false);
        seek.setProgressDrawable(new ColorDrawable(Color.TRANSPARENT));
        seek.setContentDescription(e.name());
        sliderZones.add(seek);
        int initial=Math.max(0,e.fill());
        seek.setProgress(initial);
        View fillView=new View(this);fillView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        fillView.setBackground(track);progress.setLevel(initial*100);
        tile.addView(fillView,new FrameLayout.LayoutParams(-1,-1));
        tile.addView(seek,new FrameLayout.LayoutParams(-1,-1));
        TextView label=title(e.label(),15);label.setMaxLines(2);label.setGravity(Gravity.CENTER);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(label,new FrameLayout.LayoutParams(-1,-1));
        final boolean[] canceled={false};
        seek.setOnTouchListener((v,event)->{
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN -> { canceled[0]=false;if(busy)return true;v.getParent().requestDisallowInterceptTouchEvent(true); }
                case MotionEvent.ACTION_CANCEL -> {canceled[0]=true;v.getParent().requestDisallowInterceptTouchEvent(false);}
                case MotionEvent.ACTION_UP -> v.getParent().requestDisallowInterceptTouchEvent(false);
            }
            return busy&&!coverDragging;
        });
        Runnable submit=()->{
            int fill=seek.getProgress();
            if(!seek.isAttachedToWindow()||busy||fill==initial&&e.fill()>=0)return;
            task(true,()->home.action(e.id(),Home.Device.targetFromFill(fill)));
        };
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int n,boolean user){
                progress.setLevel(n*100);
                label.setText(e.name()+" · "+n+"%");
                if(user&&!coverDragging){s.removeCallbacks(submit);s.postDelayed(submit,230);}
            }
            public void onStartTrackingTouch(SeekBar s){s.removeCallbacks(submit);coverDragging=true;}
            public void onStopTrackingTouch(SeekBar s){
                coverDragging=false;
                if(canceled[0]){s.setProgress(initial);label.setText(e.label());return;}
                submit.run();
            }
        });
        if(e.coverService(Home.STOP)!=null){
            LinearLayout row=linear(true);
            row.addView(tile,new LinearLayout.LayoutParams(0,-1,1));
            TextView stop=control("■",Home.OFF,()->task(true,()->home.action(e.id(),Home.STOP)));
            stop.setContentDescription(getString(R.string.cover_stop)+": "+e.name());
            row.addView(stop,new LinearLayout.LayoutParams(dp(42),-1));
            return row;
        }
        return tile;
    }
    void pagesMenu(){
        List<WidgetSections.Section> pages=QuickWidget.sections(this,home);
        boolean direct=home.p.getBoolean("widget_direct_only",false);
        int n=pages.size();
        String[] options=new String[n+2];
        for(int i=0;i<n;i++)options[i]=pages.get(i).title();
        options[n]="+ "+pick("Seite hinzufügen","Add page");
        options[n+1]=pick("Widget scrollen: ","Widget scrolling: ")+(direct?pick("Aus","Off"):pick("An","On"));
        new AlertDialog.Builder(this).setTitle(pick("Widget-Seiten","Widget pages"))
            .setItems(options,(dialog,i)->{
                if(i==n+1){
                    home.p.edit().putBoolean("widget_direct_only",!direct).apply();
                    QuickWidget.resetSections(this);pagesMenu();return;
                }
                if(i==n&&n>=WidgetSections.MAX)return;
                editPage(i,pages);
            }).setNegativeButton(s(13),null).show();
    }
    void editPage(int index,List<WidgetSections.Section> pages){
        boolean create=index==pages.size();
        WidgetSections.Section old=create?new WidgetSections.Section("",false,Collections.emptyList()):pages.get(index);
        LinearLayout form=linear(false);form.setPadding(dp(20),dp(8),dp(20),dp(8));
        EditText name=new EditText(this);name.setSingleLine(true);name.setHint(pick("Name, z. B. Schlafzimmer","Name, e.g. Bedroom"));
        name.setText(old.title());form.addView(name);
        CheckBox all=new CheckBox(this);all.setText(pick("Alle sichtbaren Geräte","All visible devices"));all.setChecked(old.all());form.addView(all);
        TextView devices=control(pick("Geräte auswählen","Choose devices"),Home.OFF,()->{});
        List<Home.Device> visible=home.visible();
        LinkedHashSet<String> assigned=new LinkedHashSet<>(old.ids());
        devices.setOnClickListener(v->{
            String[] names=new String[visible.size()];boolean[] checks=new boolean[visible.size()];
            for(int x=0;x<names.length;x++){names[x]=visible.get(x).name();checks[x]=assigned.contains(visible.get(x).id());}
            new AlertDialog.Builder(this).setTitle(pick("Geräte für diese Seite","Devices for this page"))
                .setMultiChoiceItems(names,checks,(d,i,on)->checks[i]=on)
                .setNegativeButton(s(13),null)
                .setPositiveButton("OK",(d,w)->{
                    for(int i=0;i<names.length;i++){String id=visible.get(i).id();if(checks[i])assigned.add(id);else assigned.remove(id);}
                }).show();
        });
        devices.setEnabled(!old.all());all.setOnCheckedChangeListener((b,on)->devices.setEnabled(!on));
        add(form,devices,44);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(pick("Seite bearbeiten","Edit page")).setView(form)
            .setNegativeButton(s(13),(d,w)->pagesMenu()).setPositiveButton(pick("Speichern","Save"),null);
        if(!create)builder.setNeutralButton(pick("Seite entfernen","Remove page"),(d,w)->{pages.remove(index);savePages(pages);pagesMenu();});
        AlertDialog dialog=builder.create();dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String title=WidgetSections.title(name.getText().toString());
            if(title.isEmpty()){name.setError(pick("Bitte einen Namen eingeben","Enter a name"));return;}
            if(!all.isChecked()&&assigned.isEmpty()){
                Toast.makeText(this,pick("Mindestens ein Gerät auswählen","Choose at least one device"),Toast.LENGTH_SHORT).show();return;
            }
            WidgetSections.Section entry=new WidgetSections.Section(title,all.isChecked(),new ArrayList<>(assigned));
            if(create)pages.add(entry);else pages.set(index,entry);
            savePages(pages);dialog.dismiss();pagesMenu();
        });
    }
    void savePages(List<WidgetSections.Section> pages){
        home.p.edit().putString("widget_sections",WidgetSections.encode(pages)).apply();
        appSection=0;QuickWidget.resetSections(this);screen();
    }
    void menu(){
        String[] options={s(4),s(7),"Language",s(8),extra(0),privacyLabel(),pick("Widget-Seiten","Widget pages")};
        new AlertDialog.Builder(this).setTitle(s(3)).setItems(options,(d,i)->{
            switch(i){
                case 0 -> devices();
                case 1 -> {AppWidgetManager m=AppWidgetManager.getInstance(this);if(m.isRequestPinAppWidgetSupported())m.requestPinAppWidget(new ComponentName(this,QuickWidget.class),null,null);else Toast.makeText(this,"Home screen → Widgets → Quick Bar",Toast.LENGTH_LONG).show();}
                case 2 -> language();
                case 4 -> new DeviceSortDialog(this,home.visible()).show();
                case 5 -> privacy();
                case 6 -> pagesMenu();
                case 3 -> new AlertDialog.Builder(this).setTitle(s(8)).setMessage(home.demo()?"Demo":home.p.getString("base",""))
                  .setNegativeButton(s(13),null).setPositiveButton(s(15),(q,w)->{home.p.edit().remove("states").remove("secret").remove("base").remove("demo").remove("selection").remove("order").remove("widget_sections").apply();QuickWidget.resetOrder(this);screen();}).show();
            }
        }).setNegativeButton(s(13),null).show();
    }
    void devices(){
        List<Home.Device> all=home.cached();
        ArrayList<String> order=new ArrayList<>();for(Home.Device e:home.visible())order.add(e.id());
        CharSequence[] names=new CharSequence[all.size()]; boolean[] checked=new boolean[all.size()];
        for(int i=0;i<all.size();i++){names[i]=all.get(i).name();checked[i]=order.contains(all.get(i).id());}
        new AlertDialog.Builder(this).setTitle(s(4)).setMultiChoiceItems(names,checked,(d,i,on)->{String id=all.get(i).id();order.remove(id);if(on)order.add(id);})
          .setNegativeButton(s(13),null).setPositiveButton("OK",(d,w)->{home.select(order);QuickWidget.resetOrder(this);screen();}).show();
    }
    interface Job {void run()throws Exception;}
    void task(boolean redraw,Job j){
        if(busy)return;busy=true;
        Home.IO.execute(()->{try{List<Home.Device> previous=home.cached();j.run();boolean changed=!previous.equals(home.cached());runOnUiThread(()->{busy=false;if(redraw||changed)QuickWidget.update(this);if(redraw||changed&&!form)screen();});}
        catch(Exception e){runOnUiThread(()->{busy=false;if(redraw)Toast.makeText(this,s(14),Toast.LENGTH_LONG).show();});}});
    }
}
