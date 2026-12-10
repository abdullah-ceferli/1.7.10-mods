package dev.industrialtechnology.furniture;
import java.util.*;
/** Immutable cuboids prepared once, used by chunk meshing and collision. */
public final class KitchenShapes {
    private static final double[][][][] SOFA=new double[4][4][][];
    private static final double[][][] KNIFE=new double[4][][];
    static{
        for(int d=0;d<4;d++){
            KNIFE[d]=turn(new double[][]{{.1875,0,.1875,.8125,.0625,.8125},{.25,.0625,.25,.75,.4375,.75},{.21875,.4375,.21875,.78125,.5,.78125}},d);
            for(int j=0;j<4;j++){
                List<double[]> b=new ArrayList<double[]>();
                b.add(new double[]{0,.25,.125,1,.5,1});b.add(new double[]{0,.5,.8125,1,1,1});
                b.add(new double[]{.0625,0,.1875,.1875,.25,.3125});b.add(new double[]{.8125,0,.1875,.9375,.25,.3125});b.add(new double[]{.0625,0,.8125,.1875,.25,.9375});b.add(new double[]{.8125,0,.8125,.9375,.25,.9375});
                if((j&1)==0)b.add(new double[]{0,.5,.125,.125,.75,.8125});
                if((j&2)==0)b.add(new double[]{.875,.5,.125,1,.75,.8125});
                for(double[] box:b){double z=box[2];box[2]=1-box[5];box[5]=1-z;}
                SOFA[d][j]=turn(b.toArray(new double[0][]),d);
            }
        }
    }
    public static double[][] sofa(int d,int j){return SOFA[d&3][j&3];}
    public static double[][] knives(int d){return KNIFE[d&3];}
    public static double[][] turn(double[][] source,int d){double[][] out=new double[source.length][6];for(int i=0;i<out.length;i++){double[] b=source[i].clone();for(int t=0;t<d;t++){double x=b[0],X=b[3];b[0]=1-b[5];b[3]=1-b[2];b[2]=x;b[5]=X;}out[i]=b;}return out;}
    private KitchenShapes(){}
}
