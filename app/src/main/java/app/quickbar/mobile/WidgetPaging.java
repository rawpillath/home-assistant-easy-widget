package app.quickbar.mobile;

final class WidgetPaging {
    static int limit(int width) { return Math.max(1,Math.min(5,(width-14)/100)); }
    static int verticalLimit(int height){return Math.max(1,Math.min(10,(height-42)/77));}
    static int last(int total,int limit) { return (Math.max(1,total)-1) / Math.max(1,limit); }
    static int clamp(int page,int total,int limit) { return Math.max(0,Math.min(last(total,limit),page)); }
    static long rowId(String id) {
        long h=0xcbf29ce484222325L;
        for(int i=0;i<id.length();i++){h^=id.charAt(i);h*=0x100000001b3L;}
        return h;
    }
}
