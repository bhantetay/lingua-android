package org.lingua.reader;

import java.util.List;

public class ScreenStateTest {
    public static void main(String[] args){
        ScreenState session=new ScreenState();
        session.remember("settings",242);
        session.remember("study:si",330);
        assert session.offset("settings")==242;
        assert session.offset("study:th")==0;
        session.remember("settings",0);
        assert session.offset("settings")==0;
        for(int i=1;i<=32;i++)session.remember("library:"+i,i);
        assert session.offset("study:si")==0;
        assert session.offset("library:32")==32;
        assert !ScreenState.subset(0,3);
        assert !ScreenState.subset(3,3);
        assert ScreenState.subset(1,3);
        assert !ScreenState.offerFiltered(List.of(4,1),List.of(1,4),3);
        assert ScreenState.offerFiltered(List.of(4,1),List.of(1,5),3);
        assert !ScreenState.offerFiltered(List.of(4,1,5),List.of(1),3);
        assert !ScreenState.offerFiltered(List.of(),List.of(1),3);
    }
}
