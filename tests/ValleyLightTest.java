package org.lingua.reader;

public class ValleyLightTest {
    public static void main(String[] args){
        ValleyLight night=new ValleyLight(0,3000),day=new ValleyLight(720,0);
        assert night.night==1&&night.daylight==0&&night.zen==0xff070f2b;
        assert day.night==0&&day.daylight==1&&day.sy==68;
        assert new ValleyLight(1440,0).mid==night.mid;
        assert new ValleyLight(-1,-25).minute==1439&&new ValleyLight(60,-1).words==0;
        assert new ValleyLight(0,100000).words==3000;
        assert day.canShow(720,false);
        assert !day.canShow(721,false)&&day.canShow(721,true);
        assert !day.canShow(719,true)&&!day.canShow(722,true);
        assert !day.canShow(0,false)&&!night.canShow(720,true);
        ValleyLight late=new ValleyLight(1439,0);
        assert late.canShow(0,true)&&!late.canShow(0,false);
        for(int t=0;t<1440;t++){
            ValleyLight l=new ValleyLight(t,464);
            assert l.night>=0&&l.night<=1&&l.beam>=0&&l.beam<=1;
            assert l.grow(228,421)==1&&l.grow(417,674)>0&&l.grow(417,674)<1;
            assert l.grow(1215,2460)==0;
            assert (l.zen>>>24)==255&&(l.green>>>24)==255;
        }
        assert new ValleyLight(1052,464).warm>.99;
        assert night.grow(1950,3000)==1&&day.grow(5,250)==0;
        assert ValleyLight.mix(0xff0000ff,0xffff0000,.5)==0xff800080;
        assert ValleyLight.alpha(0xff009944,.5)==0x80009944;
    }
}
