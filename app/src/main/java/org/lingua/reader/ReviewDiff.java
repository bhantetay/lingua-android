package org.lingua.reader;

import java.text.BreakIterator;
import java.util.Locale;

/** One changed span with enough surrounding text to place it. Never alters either stored value. */
final class ReviewDiff {
    private static final int CONTEXT=34;
    final String left,right,shortLeft,shortRight,oldValue,newValue;
    ReviewDiff(String before,String after){
        int start=0,end=0,n=Math.min(before.length(),after.length());
        while(start<n&&before.charAt(start)==after.charAt(start))start++;
        while(end<n-start&&before.charAt(before.length()-end-1)==after.charAt(after.length()-end-1))end++;
        BreakIterator a=BreakIterator.getCharacterInstance(Locale.ROOT),b=BreakIterator.getCharacterInstance(Locale.ROOT);
        a.setText(before);b.setText(after);
        while(start>0&&(!a.isBoundary(start)||!b.isBoundary(start)))start--;
        while(end>0&&(!a.isBoundary(before.length()-end)||!b.isBoundary(after.length()-end)))end--;
        left=before.substring(0,start);right=before.substring(before.length()-end);
        oldValue=before.substring(start,before.length()-end);
        newValue=after.substring(start,after.length()-end);
        int l=Math.max(0,start-CONTEXT),r=Math.min(CONTEXT,end);
        // Prefer a nearby whole word. For unspaced scripts keep the full context budget.
        if(l>0&&!Character.isWhitespace(left.charAt(l-1))){
            for(int i=l;i<l+12;i++)if(Character.isWhitespace(left.charAt(i))){l=i+1;break;}
        }
        if(r<end&&!Character.isWhitespace(right.charAt(r))){
            for(int i=r-1;i>=r-12;i--)if(Character.isWhitespace(right.charAt(i))){r=i;break;}
        }
        shortLeft=l>0?"…"+left.substring(a.following(l-1)):left;
        shortRight=r<end?right.substring(0,a.preceding(before.length()-end+r+1)-(before.length()-end))+"…":right;
    }
    boolean shortened(){return !left.equals(shortLeft)||!right.equals(shortRight);}
}
