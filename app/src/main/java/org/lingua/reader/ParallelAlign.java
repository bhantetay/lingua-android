package org.lingua.reader;
import java.util.*;
/** Monotonic length-based alignment; no text discarded or duplicated. */
final class ParallelAlign {
    static final class Pair { final String original,translation; Pair(String a,String b){original=a;translation=b;} }
    static List<Pair> align(List<String> a,List<String> b){
        int n=a.size(),m=b.size();if(n==0||m==0)throw new IllegalArgumentException("Both texts must contain sections");
        if(n==m){List<Pair> out=new ArrayList<>();for(int i=0;i<n;i++)out.add(new Pair(a.get(i),b.get(i)));return out;}
        if(n>700||m>700)throw new IllegalArgumentException("Split the chapter into smaller chapters (max 700 sections for automatic alignment)");
        double[] x=prefix(a),y=prefix(b);double ratio=y[m]/x[n];double[][] cost=new double[n+1][m+1];short[][] prev=new short[n+1][m+1];for(double[] row:cost)Arrays.fill(row,Double.POSITIVE_INFINITY);cost[0][0]=0;
        int maxA=Math.min(n,Math.max(3,(int)Math.ceil((double)n/m)+1)),maxB=Math.min(m,Math.max(3,(int)Math.ceil((double)m/n)+1));
        if(maxA>30||maxB>30)return proportional(a,b);
        for(int i=0;i<n;i++)for(int j=0;j<m;j++){if(!Double.isFinite(cost[i][j]))continue;for(int u=1;u<=Math.min(maxA,n-i);u++)for(int v=1;v<=Math.min(maxB,m-j);v++){
            double expected=(x[i+u]-x[i])*ratio,actual=y[j+v]-y[j];double delta=Math.abs(Math.log((actual+12)/(expected+12)));double boundary=Math.abs(x[i+u]/x[n]-y[j+v]/y[m]);double c=cost[i][j]+delta+boundary*2+0.42*(u+v-2);
            if(c<cost[i+u][j+v]){cost[i+u][j+v]=c;prev[i+u][j+v]=(short)(u*1024+v);}
        }}
        // Store moves as signed short only for small groups; use proportional fallback for very unequal text.
        if(maxA>30||maxB>30||!Double.isFinite(cost[n][m]))return proportional(a,b);
        ArrayList<Pair> result=new ArrayList<>();int i=n,j=m;while(i>0&&j>0){int code=prev[i][j]&0xffff,u=code/1024,v=code%1024;if(u==0||v==0||u>i||v>j)return proportional(a,b);result.add(new Pair(join(a,i-u,i),join(b,j-v,j)));i-=u;j-=v;}if(i!=0||j!=0)return proportional(a,b);Collections.reverse(result);return result;
    }
    private static List<Pair> proportional(List<String>a,List<String>b){int groups=Math.min(a.size(),b.size());ArrayList<Pair> r=new ArrayList<>();for(int i=0;i<groups;i++)r.add(new Pair(join(a,i*a.size()/groups,(i+1)*a.size()/groups),join(b,i*b.size()/groups,(i+1)*b.size()/groups)));return r;}
    private static String join(List<String> a,int start,int end){return String.join("\n",a.subList(start,end));}
    private static double[] prefix(List<String> a){double[] x=new double[a.size()+1];for(int i=0;i<a.size();i++)x[i+1]=x[i]+Math.max(1,a.get(i).codePointCount(0,a.get(i).length()));return x;}
}
