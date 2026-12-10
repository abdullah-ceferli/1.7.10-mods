package dev.industrialtechnology.furniture;

/** Shared immutable cuboids: no per-frame or per-collision shape construction. */
public final class FurnitureShape {
    public static final double[][] TABLE={{0,.875,0,1,1,1},{.0625,0,.0625,.1875,.875,.1875},{.8125,0,.0625,.9375,.875,.1875},{.0625,0,.8125,.1875,.875,.9375},{.8125,0,.8125,.9375,.875,.9375}};
    private static final double[][] CHAIR={{.0625,.4375,.0625,.9375,.5625,.9375},{.0625,0,.0625,.1875,.4375,.1875},{.8125,0,.0625,.9375,.4375,.1875},{.0625,0,.8125,.1875,1.1875,.9375},{.8125,0,.8125,.9375,1.1875,.9375},{.1875,.75,.8125,.8125,.875,.9375},{.1875,1.0625,.8125,.8125,1.1875,.9375}};
    private static final double[][][] CHAIRS=new double[4][][],TABLES=new double[16][][];
    static {
        for(int d=0;d<4;d++){
            CHAIRS[d]=KitchenShapes.turn(CHAIR,d);
            for(int style=0;style<4;style++){
                // Facing south, the placer's left is east (+X).
                int[] parts=style==0?new int[]{0,1,2,3,4}:style==1?new int[]{0,2,4}:style==2?new int[]{0,1,3}:new int[]{0};
                double[][] boxes=new double[parts.length][];for(int i=0;i<parts.length;i++)boxes[i]=TABLE[parts[i]];
                TABLES[style*4+d]=KitchenShapes.turn(boxes,d);
            }
        }
    }
    public static double[][] boxes(boolean chair,int metadata){return chair?CHAIRS[metadata&3]:TABLES[metadata&15];}
    private FurnitureShape(){}
}
