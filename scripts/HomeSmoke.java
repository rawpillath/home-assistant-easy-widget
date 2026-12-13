package app.quickbar.mobile;
public class HomeSmoke {
    public static void main(String[] args)throws Exception {
        check("192.168.8.25","http://192.168.8.25:8123");
        check("http://10.2.0.1:8080/","http://10.2.0.1:8080");
        check("https://example.test/","https://example.test");
        for(String bad:new String[]{"http://example.test","http://192.168.008.025","https://user:pw@example.test","https://example.test/path","http://8.8.8.8:8123","https://example.test#key","https://example.test?token=x"}) {
            try { Home.base(bad); throw new AssertionError("URL unexpectedly accepted "+bad); }
            catch(java.io.IOException|java.net.URISyntaxException expected){}
        }
        if(!Home.idSafe("light.example")||Home.idSafe("cover.x/../switch.x")||Home.idSafe("lock.example"))
            throw new AssertionError("entity ID guard");
        pageCoverage(0,1); pageCoverage(1,1); pageCoverage(51,3); pageCoverage(51,5);
        if(WidgetPaging.clamp(-2,11,3)!=0||WidgetPaging.clamp(99,11,3)!=3)throw new AssertionError("page bounds");
        if(WidgetPaging.rowId("light.a")==WidgetPaging.rowId("light.b"))throw new AssertionError("row ids");
        java.util.List<String> a=java.util.Arrays.asList("a","b","c","d");
        java.util.List<String> sorted=DeviceOrder.arrange(a,java.util.Arrays.asList("d","missing","b","d"));
        if(!sorted.equals(java.util.Arrays.asList("d","b","a","c")))throw new AssertionError("saved order, new arrivals, and missing IDs");
        if(!DeviceOrder.move(sorted,"c",0)||!sorted.equals(java.util.Arrays.asList("c","d","b","a")))throw new AssertionError("move to top");
        if(!DeviceOrder.move(sorted,"c",4)||!sorted.equals(java.util.Arrays.asList("d","b","a","c")))throw new AssertionError("move to bottom");
        if(DeviceOrder.move(sorted,"b",2)||DeviceOrder.move(sorted,"invalid",0)||DeviceOrder.move(sorted,"b",9))throw new AssertionError("no-op or invalid drops");
        if(!DeviceOrder.arrange(java.util.Arrays.asList("a","c"),sorted).equals(java.util.Arrays.asList("a","c")))throw new AssertionError("hidden devices must not be re-enabled");
        java.util.List<String> widgetOrder=new java.util.ArrayList<>(java.util.Arrays.asList("a","b","c","d"));
        if(!DeviceOrder.step(widgetOrder,"c",-1)||!widgetOrder.equals(java.util.Arrays.asList("a","c","b","d")))throw new AssertionError("widget up");
        if(!DeviceOrder.step(widgetOrder,"c",1)||!widgetOrder.equals(a))throw new AssertionError("widget down");
        if(DeviceOrder.step(widgetOrder,"a",-1)||DeviceOrder.step(widgetOrder,"d",1)||DeviceOrder.step(widgetOrder,"x",-1)||DeviceOrder.step(widgetOrder,"b",2))throw new AssertionError("widget boundary validation");
        Home.Device lightOn=new Home.Device("light.bedroom","Bedroom","on",35,7);
        Home.Device lightOff=new Home.Device("light.bedroom","Bedroom","off",35,7);
        Home.Device blind=new Home.Device("cover.blind","Blind","open",25,7);
        Home.Device endOnly=new Home.Device("cover.relay","Relay","closed",-1,3);
        Home.Device setOnly=new Home.Device("cover.shade","Shade","open",80,4);
        Home.Device unavailable=new Home.Device("cover.blind","Blind","unavailable",-1,7);
        if(!lightOn.lit()||lightOff.lit()||lightOn.cover()||lightOn.fill()!=-1||lightOff.fill()!=-1||lightOn.coverService(100)!=null)
            throw new AssertionError("lights must have only an on/off state and no position");
        if(blind.fill()!=75||endOnly.fill()!=100||blind.lit()||unavailable.usable()||unavailable.fill()!=-1)
            throw new AssertionError("roller fill and availability");
        if(!"open_cover".equals(blind.coverService(100))||!"close_cover".equals(blind.coverService(0))
            ||!"set_cover_position".equals(blind.coverService(50))||!"set_cover_position".equals(setOnly.coverService(100))
            ||endOnly.coverService(50)!=null||blind.coverService(101)!=null)
            throw new AssertionError("roller action mapping and capability checks");
        if(!Home.Device.widgetCommand("light.bedroom",null)||Home.Device.widgetCommand("light.bedroom",0)
            ||Home.Device.widgetCommand("cover.blind",null)||!Home.Device.widgetCommand("cover.blind",50)
            ||!Home.Device.widgetCommand("cover.blind",0)||!Home.Device.widgetCommand("cover.blind",100))
            throw new AssertionError("widget command isolation");
        if(Home.Device.targetFromFill(100)!=0||Home.Device.targetFromFill(0)!=100||Home.Device.targetFromFill(30)!=70)
            throw new AssertionError("inline fill is inverse of Home Assistant target position");
        for(String id:new String[]{"light.bedroom","switch.hall","cover.blind"}){
            for(Integer value:new Integer[]{null,0,100}){
                WidgetTap.Command command=WidgetTap.decode(WidgetTap.encode(id,value));
                if(Home.Device.widgetCommand(id,value)){
                    if(command==null||!id.equals(command.id())||!java.util.Objects.equals(value,command.position()))throw new AssertionError("direct tap round-trip");
                }else if(command!=null)throw new AssertionError("direct tap must reject mismatched device action");
            }
        }
        for(String bad:new String[]{"cover.blind:42","light.bedroom:100","cover.blind:100:0","cover.blind/../light.x","lock.entry","cover.blind:"})
            if(WidgetTap.decode(bad)!=null)throw new AssertionError("invalid widget command");
        for(int height:new int[]{70,125,180,395,1000})pageCoverage(59,WidgetPaging.verticalLimit(height));
        if(!Home.matchesLightCommand(lightOn,"turn_on")||!Home.matchesLightCommand(lightOff,"turn_off")
            ||Home.matchesLightCommand(lightOff,"turn_on")||Home.matchesLightCommand(null,"turn_off")
            ||Home.matchesLightCommand(blind,"turn_off"))throw new AssertionError("only a reported light state confirms a color change");
        Home.Device stopBlind=new Home.Device("cover.blind","Blind","closing",22,15);
        if(!"stop_cover".equals(stopBlind.coverService(Home.STOP))||blind.coverService(Home.STOP)!=null
            ||WidgetTap.decode("cover.blind:-2").position()!=Home.STOP||WidgetTap.decode("light.bedroom:-2")!=null)
            throw new AssertionError("stop capability and direction-independent routing");
        Home.Device staleAtEnd=new Home.Device("cover.blind","Blind","closed",22,15);
        Home.Device atMidpoint=new Home.Device("cover.blind","Blind","open",22,15);
        Home.Device closingAtZero=new Home.Device("cover.blind","Blind","closing",0,15);
        Home.Device fullyOpen=new Home.Device("cover.blind","Blind","open",100,15);
        if(staleAtEnd.fill()!=100||!staleAtEnd.label().endsWith("100%")
            ||!endOnly.label().endsWith("100%")||!Home.coverArrived(staleAtEnd,0)
            ||Home.coverArrived(stopBlind,0)||Home.coverArrived(closingAtZero,0)||Home.coverArrived(atMidpoint,0)
            ||atMidpoint.fill()!=78||Home.coverArrived(atMidpoint,100)||!Home.coverArrived(fullyOpen,100)
            ||!Home.coverArrived(atMidpoint,22)||Home.coverArrived(stopBlind,22)
            ||!Home.coverArrived(atMidpoint,Home.STOP)||Home.coverArrived(stopBlind,Home.STOP)
            ||Home.coverArrived(lightOn,0)||Home.coverArrived(unavailable,0))
            throw new AssertionError("stop then close: intermediate and moving states must not end follow-up; reported closed wins over stale position");
        if(WidgetTap.decode("cover.blind:25").position()!=25||WidgetTap.decode("cover.blind:75").position()!=75)
            throw new AssertionError("position presets");
        var pages=java.util.List.of(new WidgetSections.Section("Alle",true,java.util.List.of()),
            new WidgetSections.Section("Schlafzimmer 🌙",false,java.util.List.of("light.bedroom","cover.blind")),
            new WidgetSections.Section("Nur Rollo",false,java.util.List.of("cover.blind")));
        var restored=WidgetSections.decode(WidgetSections.encode(pages),"All devices");
        if(!pages.equals(restored)||!WidgetSections.decode("invalid","Alle Geräte").get(0).all()
            ||WidgetSections.index(20,3)!=2||WidgetSections.index(-1,3)!=0)throw new AssertionError("section persistence and defaults");
        if(!WidgetSections.devices(java.util.List.of(blind,lightOn),restored.get(1)).equals(java.util.List.of(blind,lightOn))
            ||!WidgetSections.devices(java.util.List.of(blind,lightOn),restored.get(2)).equals(java.util.List.of(blind)))
            throw new AssertionError("sections preserve manual order and filter visibility");
        var fresh=WidgetSections.decode("","Alle Geräte");
        if(fresh.size()!=1||!fresh.get(0).all()||!"Alle Geräte".equals(fresh.get(0).title())
            ||!WidgetSections.devices(java.util.List.of(blind,lightOn),fresh.get(0)).equals(java.util.List.of(blind,lightOn)))
            throw new AssertionError("fresh setup shows one titled page with all devices");
        if(WidgetPaging.swipeStep(-100,10,54)!=1||WidgetPaging.swipeStep(100,10,54)!=-1
            ||WidgetPaging.swipeStep(40,0,54)!=0||WidgetPaging.swipeStep(80,85,54)!=0
            ||WidgetPaging.swipeStep(90,65,54)!=0||WidgetPaging.swipeStep(Float.NaN,0,54)!=0)
            throw new AssertionError("only a decisive horizontal swipe changes pages");
        System.out.println("Android URL, entity gate, widget paging, device ordering, and light/cover widget smoke tests passed.");
    }
    static void pageCoverage(int n,int width) {
        int found=0;
        for(int p=0;p<=WidgetPaging.last(n,width);p++)found+= Math.min((p+1)*width,n)-p*width;
        if(found!=n) throw new AssertionError("some selected devices cannot be reached");
    }
    static void check(String in,String out)throws Exception {
        if(!Home.base(in).equals(out))throw new AssertionError("incorrect normalization");
    }
}
