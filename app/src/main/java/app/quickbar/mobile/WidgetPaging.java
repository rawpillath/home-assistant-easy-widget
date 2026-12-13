package app.quickbar.mobile;

final class WidgetPaging {
    static int verticalLimit(int height){return Math.max(1,Math.min(10,(height-76)/77));}
    static int swipeStep(float dx,float dy,int threshold){
        if(!Float.isFinite(dx)||!Float.isFinite(dy)||Math.abs(dx)<threshold||Math.abs(dx)<1.55f*Math.abs(dy))return 0;
        return dx<0?1:-1;
    }
    static int last(int total,int limit) { return (Math.max(1,total)-1) / Math.max(1,limit); }
    static int clamp(int page,int total,int limit) { return Math.max(0,Math.min(last(total,limit),page)); }
    static long rowId(String id) {
        long h=0xcbf29ce484222325L;
        for(int i=0;i<id.length();i++){h^=id.charAt(i);h*=0x100000001b3L;}
        return h;
    }
}
