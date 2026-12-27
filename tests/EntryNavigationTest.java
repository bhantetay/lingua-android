package org.lingua.reader;
public class EntryNavigationTest {
    public static void main(String[] args){
        int[] filtered={19,2,24};
        assert filtered[EntryNavigation.target(0,1,3)]==2;
        assert filtered[EntryNavigation.target(2,-1,3)]==2;
        assert EntryNavigation.target(0,-1,3)==-1;
        assert EntryNavigation.target(2,1,3)==-1;
        assert EntryNavigation.target(-1,1,3)==-1;
        assert EntryNavigation.target(0,1,1)==-1;
        assert EntryNavigation.target(0,1,0)==-1;
        assert EntryNavigation.turn(-160,15,720,2)==1;
        assert EntryNavigation.turn(190,-32,720,2)==-1;
        assert EntryNavigation.turn(135,0,720,2)==0;
        assert EntryNavigation.turn(-190,165,720,2)==0;
        assert EntryNavigation.turn(15,400,720,2)==0;
        assert EntryNavigation.turn(0,0,720,2)==0;
        System.out.println("Filtered navigation, edges and swipe intent passed");
    }
}
