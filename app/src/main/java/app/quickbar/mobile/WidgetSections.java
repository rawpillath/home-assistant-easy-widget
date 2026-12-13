package app.quickbar.mobile;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

final class WidgetSections {
    static final int MAX=20;
    record Section(String title,boolean all,List<String> ids) {
        boolean shows(String id){return all||ids.contains(id);}
    }
    static String title(String raw){
        String s=raw.trim();
        int n=s.codePointCount(0,s.length());
        return n>28?s.substring(0,s.offsetByCodePoints(0,28)):s;
    }
    static String encode(List<Section> sections){
        List<String> lines=new ArrayList<>();
        for(Section s:sections){
            if(lines.size()>=MAX)break;
            String name=Base64.getUrlEncoder().withoutPadding().encodeToString(title(s.title).getBytes(StandardCharsets.UTF_8));
            lines.add(name+":"+(s.all?"*":String.join(",",s.ids)));
        }
        return String.join("\n",lines);
    }
    static List<Section> decode(String raw,String defaultTitle){
        List<Section> result=new ArrayList<>();
        for(String line:raw.split("\n")){
            if(result.size()>=MAX)break;
            String[] fields=line.split(":",-1);
            if(fields.length!=2)continue;
            try{
                String name=title(new String(Base64.getUrlDecoder().decode(fields[0]),StandardCharsets.UTF_8));
                if(name.isEmpty())continue;
                boolean all=fields[1].equals("*");
                List<String> ids=new ArrayList<>();
                if(!all)for(String id:fields[1].split(","))if(Home.idSafe(id)&&!ids.contains(id))ids.add(id);
                result.add(new Section(name,all,ids));
            }catch(IllegalArgumentException ignored){}
        }
        if(result.isEmpty())result.add(new Section(defaultTitle,true,new ArrayList<>()));
        return result;
    }
    static int index(int i,int n){return Math.max(0,Math.min(n-1,i));}
    static List<Home.Device> devices(List<Home.Device> all,Section section){
        List<Home.Device> result=new ArrayList<>();
        for(Home.Device e:all)if(section.shows(e.id()))result.add(e);
        return result;
    }
}
