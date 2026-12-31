package fr.voidscythe;

/** Independent resolution-adaptive positioning for the two weapon panels. */
final class HudPlacement {
    static final int WIDTH=145, MARGIN=7;
    record Position(double x,double y){
        Position {x=unit(x);y=unit(y);}
    }
    record Bounds(int x,int y,int width,int height){
        boolean contains(double px,double py){return px>=x&&px<x+width&&py>=y&&py<y+height;}
    }
    static int height(boolean spear){return 21+(spear?8:4)*11;}
    private static double unit(double n){return Double.isFinite(n)?Math.max(0,Math.min(1,n)):0;}
    private static int margin(int screen,int panel){return Math.min(MARGIN,Math.max(0,(screen-panel)/2));}
    static Bounds bounds(Position p,int width,int height,boolean spear){
        int ph=height(spear);
        int mx=margin(width,WIDTH),my=margin(height,ph);
        int sx=Math.max(0,width-WIDTH-2*mx),sy=Math.max(0,height-ph-2*my);
        int x=p==null?mx:mx+(int)Math.round(p.x()*sx);
        int y=p==null?Math.max(my,height-60-ph):my+(int)Math.round(p.y()*sy);
        return new Bounds(x,y,WIDTH,ph);
    }
    static Position position(double x,double y,int width,int height,boolean spear){
        int ph=height(spear);
        int mx=margin(width,WIDTH),my=margin(height,ph);
        int sx=Math.max(0,width-WIDTH-2*mx),sy=Math.max(0,height-ph-2*my);
        return new Position(sx==0?0:(x-mx)/sx,sy==0?0:(y-my)/sy);
    }
    private HudPlacement(){}
}
