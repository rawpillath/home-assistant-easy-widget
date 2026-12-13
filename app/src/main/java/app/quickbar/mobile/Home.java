package app.quickbar.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.*;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

final class Home {
    static final int STOP=-2;
    static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final ScheduledExecutorService COVER_CLOCK=Executors.newSingleThreadScheduledExecutor();
    private static final Map<String,Object> COVER_READS=new HashMap<>(); // Access only on IO.
    static final int MINT=0xff97e6cc, DARK=0xff101424, OFF=0xff343b51;
    static final String KEY="quickbar-token";
    final SharedPreferences p;
    final Context app;
    Home(Context c) {app=c.getApplicationContext();p=app.getSharedPreferences("quickbar",0);}
    record Device(String id,String name,String state,int position,int features) {
        boolean cover(){return id.startsWith("cover.");}
        boolean moving(){return "opening".equals(state)||"closing".equals(state);}
        boolean usable(){return cover() ? Arrays.asList("open","closed","opening","closing").contains(state) && (features&15)!=0 : state.equals("on")||state.equals("off");}
        String label(){int f=fill();return cover()&&f>=0?name+" · "+f+"%":name;}
        boolean lit(){return !cover()&&state.equals("on");}
        int fill(){return !cover()?-1:state.equals("closed")?100:position>=0&&position<=100?100-position:state.equals("open")?0:-1;}
        static int targetFromFill(int fill){if(fill<0||fill>100)throw new IllegalArgumentException("Invalid fill");return 100-fill;}
        String coverService(int target){
            if(!cover())return null;
            if(target==STOP)return (features&8)!=0?"stop_cover":null;
            if(target<0||target>100)return null;
            if(target==0&&(features&2)!=0)return "close_cover";
            if(target==100&&(features&1)!=0)return "open_cover";
            return (features&4)!=0?"set_cover_position":null;
        }
        static boolean widgetCommand(String id,Integer position){
            return id.startsWith("cover.")?position!=null&&(position==STOP||position==0||position==25||position==50||position==75||position==100):position==null;
        }
    }
    static boolean idSafe(String id){return id.matches("(light|switch|cover)\\.[a-z0-9_]+");}
    static boolean lan(String h) {
        if (!h.matches("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}")) return false;
        String[] parts=h.split("\\."); int[] n=new int[4];
        for(int i=0;i<4;i++){n[i]=Integer.parseInt(parts[i]); if(n[i]>255||!parts[i].equals(""+n[i]))return false;}
        return n[0]==10 || n[0]==192&&n[1]==168 || n[0]==172&&n[1]>=16&&n[1]<=31;
    }
    static String base(String raw) throws Exception {
        String s=raw.trim();
        if(!s.contains("://")) s="http://"+s;
        URI u=new URI(s); String h=u.getHost(); String scheme=u.getScheme().toLowerCase(Locale.ROOT);
        if(h==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null||
            !(u.getPath()==null||u.getPath().isEmpty()||u.getPath().equals("/"))||
            !(scheme.equals("https")||scheme.equals("http")&&lan(h))||u.getPort()>65535||u.getPort()==0)
            throw new IOException("HTTPS or private IPv4 address required");
        return new URI(scheme,null,h,u.getPort()<0&&scheme.equals("http")?8123:u.getPort(),null,null,null).toASCIIString();
    }
    javax.crypto.SecretKey key() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if(!ks.containsAlias(KEY)){
            KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            return g.generateKey();
        }
        return (javax.crypto.SecretKey)ks.getKey(KEY,null);
    }
    String token() throws Exception {
        String[] data=p.getString("secret","").split(":"); if(data.length!=2)throw new IOException("No login");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(data[0],Base64.NO_WRAP)));
        return new String(c.doFinal(Base64.decode(data[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);
    }
    static Object req(String base,String token,String path,JSONObject body) throws Exception {
        return req(base,token,path,body,1800,2200);
    }
    static Object req(String base,String token,String path,JSONObject body,int connectMs,int readMs) throws Exception {
        if(!token.matches("[A-Za-z0-9._~-]{10,4096}"))throw new IOException("Invalid token");
        HttpURLConnection c=(HttpURLConnection)new URL(base+path).openConnection(Proxy.NO_PROXY);
        c.setInstanceFollowRedirects(false); c.setConnectTimeout(connectMs); c.setReadTimeout(readMs);
        c.setRequestProperty("Authorization","Bearer "+token); c.setRequestProperty("Accept","application/json");
        try {
            if(body!=null){ c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
                try(OutputStream o=c.getOutputStream()){o.write(body.toString().getBytes(StandardCharsets.UTF_8));}}
            int code=c.getResponseCode(); if(code/100!=2)throw new IOException("HTTP "+code);
            try(InputStream in=c.getInputStream(); ByteArrayOutputStream buf=new ByteArrayOutputStream()){
                byte[] b=new byte[4096]; int k; while((k=in.read(b))!=-1){if(buf.size()+k>16*1024*1024)throw new IOException("Response too large");buf.write(b,0,k);}
                return new JSONTokener(buf.toString("UTF-8")).nextValue();
            }
        }finally{c.disconnect();}
    }
    static Device parse(JSONObject o) {
        String id=o.optString("entity_id"); if(!idSafe(id))return null;
        JSONObject a=o.optJSONObject("attributes"); if(a==null)a=new JSONObject();
        if(id.startsWith("cover.") && !Arrays.asList("","blind","shutter","shade","curtain").contains(a.optString("device_class")))return null;
        String name=a.optString("friendly_name",id); if(name.length()>100)name=name.substring(0,100);
        int pos=id.startsWith("cover.")?a.optInt("current_position",-1):-1; if(pos<0||pos>100)pos=-1;
        return new Device(id,name,o.optString("state"),pos,a.optInt("supported_features"));
    }
    static List<Device> readList(JSONArray xs) {
        ArrayList<Device> r=new ArrayList<>(); for(int i=0;i<xs.length();i++){JSONObject o=xs.optJSONObject(i); if(o==null)continue; Device e=parse(o); if(e!=null)r.add(e);}
        r.sort(Comparator.comparing(Device::name,String.CASE_INSENSITIVE_ORDER).thenComparing(Device::id));return r;
    }
    void login(String url,String t) throws Exception {
        String addr=base(url), tok=t.trim();
        JSONArray xs=(JSONArray) req(addr,tok,"/api/states",null);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,key());
        String crypt=Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(c.doFinal(tok.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
        if(!p.edit().remove("selection").remove("order").remove("widget_sections").putString("base",addr).putString("secret",crypt).putBoolean("demo",false).putString("states",encodeStates(readList(xs))).commit()) throw new IOException("Storage unavailable");
    }
    List<Device> cached() {
        try{return readList(new JSONArray(p.getString("states","[]")));}catch(Exception e){return new ArrayList<>();}
    }
    void saveStates(List<Device> ds) throws JSONException { p.edit().putString("states",encodeStates(ds)).apply(); }
    boolean demo(){return p.getBoolean("demo",false);}
    boolean ready(){return demo()||p.contains("secret");}
    void seedDemo() throws JSONException {
        JSONArray xs=new JSONArray();
        for(String[] d:new String[][]{
            {"light.study","Study","off"},{"light.kitchen","Kitchen","on"},{"switch.hall","Hall","off"},
            {"cover.blind","Blind","open"},{"light.bedroom","Bedroom","off"},{"light.desk","Desk","on"},
            {"light.landing","Landing","off"},{"switch.corner","Corner","off"},{"light.reading","Reading","on"}
        }){
            JSONObject a=new JSONObject().put("friendly_name",d[1]);
            if(d[0].startsWith("cover."))a.put("current_position",75).put("supported_features",7).put("device_class","blind");
            xs.put(new JSONObject().put("entity_id",d[0]).put("state",d[2]).put("attributes",a));
        }
        p.edit().remove("base").remove("secret").remove("selection").remove("order").remove("widget_sections").putBoolean("demo",true).putString("states",xs.toString()).apply();
    }
    void refresh() throws Exception {
        if(!ready()||demo())return;
        JSONArray r=(JSONArray)req(p.getString("base",""),token(),"/api/states",null);
        saveStates(readList(r));
    }
    static String encodeStates(List<Device> ds) throws JSONException {
        JSONArray out=new JSONArray(); for(Device e:ds)out.put(new JSONObject().put("entity_id",e.id).put("state",e.state)
          .put("attributes",new JSONObject().put("friendly_name",e.name).put("current_position",e.position).put("supported_features",e.features)));
        return out.toString();
    }
    List<Device> visible() {
        Map<String,Device> available=new LinkedHashMap<>();
        boolean custom=p.contains("selection");
        Set<String> selected=new HashSet<>(splitIds(p.getString("selection","")));
        for(Device e:cached())if(!custom||selected.contains(e.id))available.put(e.id,e);
        List<String> priority=splitIds(p.getString("order",p.getString("selection","")));
        List<Device> result=new ArrayList<>();
        for(String id:DeviceOrder.arrange(new ArrayList<>(available.keySet()),priority))result.add(available.get(id));
        return result;
    }
    static List<String> splitIds(String raw){return raw.isEmpty()?Collections.emptyList():Arrays.asList(raw.split(","));}
    void select(List<String> es){
        SharedPreferences.Editor edit=p.edit();
        if(!p.contains("order")&&p.contains("selection")) edit.putString("order",p.getString("selection",""));
        edit.putString("selection",String.join(",",es)).apply();
    }
    boolean order(List<String> es){
        ArrayList<String> before=new ArrayList<>();for(Device d:visible())before.add(d.id);
        List<String> next=DeviceOrder.arrange(before,es);
        if(before.equals(next))return false;
        // Keep priority for devices that are hidden or temporarily unavailable.
        for(String id:splitIds(p.getString("order",p.getString("selection",""))))if(!next.contains(id))next.add(id);
        p.edit().putString("order",String.join(",",next)).putInt("order_revision",p.getInt("order_revision",0)+1).apply();
        return true;
    }
    void action(String id,Integer position) throws Exception { action(id,position,()->{},()->true); }
    // Returns true only when a read-only follow-up is scheduled.
    boolean action(String id,Integer position,Runnable finished,java.util.function.BooleanSupplier active) throws Exception {
        if(!ready()||!idSafe(id)||visible().stream().noneMatch(e->e.id.equals(id)))throw new IOException("Device not selected");
        List<Device> list=cached(); Device e;
        String b=p.getString("base",""), session=p.getString("secret",""); String tok=demo()?"":token();
        if(demo()) e=list.stream().filter(x->x.id.equals(id)).findFirst().orElse(null);
        else e=parse((JSONObject)req(b,tok,"/api/states/"+id,null)); // Never toggle from a stale widget color.
        if(e==null||!id.equals(e.id)||!e.usable())throw new IOException("Device unavailable");
        String domain=id.split("\\.")[0]; String service; int target=-1;
        JSONObject data=new JSONObject().put("entity_id",id);
        if(e.cover()){
            if(position==null)throw new IOException("Position required");
            target=position;
            service=e.coverService(target);
            if(service==null)throw new IOException("Position not supported");
            if(service.equals("set_cover_position"))data.put("position",target);
        }else{if(position!=null)throw new IOException("Invalid control"); service=e.state.equals("on")?"turn_off":"turn_on";}
        if(demo()){
            final String state=e.cover()?(target==STOP?(e.position==0?"closed":"open"):target==0?"closed":"open"):(service.equals("turn_on")?"on":"off");
            Device changed=new Device(e.id,e.name,state,target==STOP?e.position:target,e.features); list.removeIf(x->x.id.equals(id));list.add(changed);saveStates(list);
        }else{
            Object posted=req(b,tok,"/api/services/"+domain+"/"+service,data);
            Device latest=null;
            if(posted instanceof JSONArray){
                JSONArray states=(JSONArray)posted;
                for(int i=0;i<states.length();i++){
                    JSONObject o=states.optJSONObject(i);if(o==null)continue; Device candidate=parse(o);
                    if(candidate!=null&&candidate.id.equals(id)){latest=candidate;break;}
                }
            }
            // Some integrations report the switch state after acknowledging the service.
            // Recheck the state briefly, never resend a physical command.
            if(e.cover() ? latest==null : !matchesLightCommand(latest,service)){
                for(int pass=0;pass<(e.cover()?1:2);pass++){
                    try {
                        if(!e.cover())Thread.sleep(pass==0?180:450);
                        Device state=parse((JSONObject)req(b,tok,"/api/states/"+id,null));
                        if(state!=null&&state.id.equals(id))latest=state;
                        if(e.cover()||matchesLightCommand(latest,service))break;
                    }catch(InterruptedException stopped){Thread.currentThread().interrupt();break;}
                    catch(Exception unavailable){break;}
                }
            }
            if(!sameConnection(b,session))return false;
            if(latest!=null){list.removeIf(x->x.id.equals(id));list.add(latest);saveStates(list);}
            if(e.cover()){
                COVER_READS.remove(id);
                // The service response may be an intermediate position or an old snapshot.
                if(target==STOP||!coverArrived(latest,target)){
                    Object marker=new Object();
                    COVER_READS.put(id,marker);
                    trackCover(b,session,id,target,marker,System.nanoTime()+TimeUnit.SECONDS.toNanos(90),1100,0,finished,active);
                    return true;
                }
            }
        }
        return false;
    }
    boolean sameConnection(String base,String session){
        return !demo()&&p.contains("secret")&&base.equals(p.getString("base",""))&&session.equals(p.getString("secret",""));
    }
    static boolean coverArrived(Device d,int target){
        if(d==null||!d.cover()||!d.usable()||d.moving())return false;
        if(target==STOP)return d.position()>=0||"closed".equals(d.state());
        if(target==0)return "closed".equals(d.state())||d.position()==0;
        if(target==100)return d.position()==100||d.position()<0&&"open".equals(d.state());
        return d.position()==target;
    }
    void trackCover(String base,String session,String id,int target,Object marker,long until,long delay,int failures,Runnable finished,java.util.function.BooleanSupplier active){
        COVER_CLOCK.schedule(()->IO.execute(()->{
            boolean again=false,failed=false;
            try{
                if(!active.getAsBoolean()||COVER_READS.get(id)!=marker||
                   !sameConnection(base,session)||System.nanoTime()>=until)return;
                Device next=parse((JSONObject)req(base,token(),"/api/states/"+id,null,700,850)); // GET only.
                if(!active.getAsBoolean()||!sameConnection(base,session))return;
                if(next!=null&&id.equals(next.id())){
                    List<Device> list=cached();
                    int index=-1;
                    for(int i=0;i<list.size();i++)if(id.equals(list.get(i).id())){index=i;break;}
                    if(index<0)return;
                    if(!next.equals(list.get(index))){
                        list.set(index,next);saveStates(list);
                        QuickWidget.redrawStates(app);
                    }
                }
                again=!coverArrived(next,target);
            }catch(Exception unavailable){
                failed=true;again=failures<2; // Retry state reads only, never commands.
            }finally{
                if(again&&System.nanoTime()<until){
                    trackCover(base,session,id,target,marker,until,target==STOP?1300:3300,failed?failures+1:0,finished,active);
                }else{
                    if(COVER_READS.get(id)==marker)COVER_READS.remove(id);
                    finished.run();
                }
            }
        }),delay,TimeUnit.MILLISECONDS);
    }
    static boolean matchesLightCommand(Device device,String service){
        return device!=null&&!device.cover()&&
            ("turn_on".equals(service)&&"on".equals(device.state())||"turn_off".equals(service)&&"off".equals(device.state()));
    }
}
