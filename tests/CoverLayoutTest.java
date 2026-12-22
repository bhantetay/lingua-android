package org.lingua.reader;

public final class CoverLayoutTest {
    public static void main(String[] args){
        for(int[] size:new int[][]{{1,1},{480,720},{800,330},{220,1450},{1800,2100},{840,1200}}){
            for(boolean fill:new boolean[]{false,true}){
                CoverLayout c=new CoverLayout(size[0],size[1],fill);
                assert c.width*10==7*c.height&&c.height<=1200&&c.width>0;
                assert Math.abs(c.left+c.right-c.width)<.01&&Math.abs(c.top+c.bottom-c.height)<.01;
                assert fill?c.left<.01&&c.top<.01:c.left>-.01&&c.top>-.01;
                assert Math.min(Math.abs(c.left),Math.abs(c.top))<.01;
            }
        }
        assert CoverLayout.terms("  ใจ ","").equals("ใจ");
        assert CoverLayout.terms("Title","Author").equals("Title Author");
        assert CoverLayout.terms("a".repeat(179)+"🌿","").length()==179;
        System.out.println("Portrait cover framing, title and author checks passed");
    }
}
