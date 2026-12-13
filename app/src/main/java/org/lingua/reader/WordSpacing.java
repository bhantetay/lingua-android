package org.lingua.reader;
import java.util.*;
/** Display-only spaces. All persistence and linguistic operations use the original offsets. */
final class WordSpacing {
    final String text; private final int[] starts,ends,raw;
    WordSpacing(String source,List<int[]> ranges,String mode){
        int n=source.length(); starts=new int[n+1];ends=new int[n+1];boolean[] split=new boolean[n+1];
        if(!"Natural".equals(mode))for(int i=1;i<ranges.size();i++){
            int[] left=ranges.get(i-1),right=ranges.get(i);int p=right[0];
            if(p>0&&p<n&&left[1]==p&&thaiWord(source,left)&&thaiWord(source,right)&&!combining(source.charAt(p)))split[p]=true;
        }
        StringBuilder out=new StringBuilder(n+32);int[] reverse=new int[2*n+1];
        for(int i=0;i<=n;i++){
            ends[i]=out.length();reverse[out.length()]=i;
            if(split[i]){out.append("Spaced".equals(mode)?' ':'\u2009');reverse[out.length()]=i;}
            starts[i]=out.length();if(i<n){out.append(source.charAt(i));reverse[out.length()]=i+1;}
        }
        text=out.toString();raw=Arrays.copyOf(reverse,text.length()+1);
    }
    private static boolean combining(char c){int t=Character.getType(c);return t==Character.NON_SPACING_MARK||t==Character.COMBINING_SPACING_MARK||t==Character.ENCLOSING_MARK||Character.isLowSurrogate(c);}
    private static boolean thaiWord(String s,int[] r){if(r[0]<0||r[1]>s.length()||r[0]>=r[1])return false;boolean letter=false;for(int i=r[0];i<r[1];i++){char c=s.charAt(i);if(c<0x0e00||c>0x0e7f||(!Character.isLetter(c)&&!combining(c)))return false;letter|=Character.isLetter(c);}return letter;}
    int start(int i){return starts[Math.max(0,Math.min(i,starts.length-1))];}
    int end(int i){return ends[Math.max(0,Math.min(i,ends.length-1))];}
    int source(int i){return raw[Math.max(0,Math.min(i,raw.length-1))];}
}
