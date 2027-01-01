package org.lingua.reader;

import java.util.HashSet;
import java.util.Set;

public class SettingsDirectoryTest {
    private static boolean has(SettingsDirectory d,String q,int page,String label){
        return d.find(q).stream().anyMatch(i->i.page==page&&i.label.equals(label));
    }
    public static void main(String[] args){
        SettingsDirectory d=new SettingsDirectory(s->s,"th",false,false,false);
        Set<Integer> destinations=new HashSet<>();
        for(int id:SettingsDirectory.HOME){
            assert destinations.add(id)&&SettingsDirectory.parent(id)==0;
            assert !SettingsDirectory.ICONS[id].isEmpty();
        }
        assert destinations.size()==10&&destinations.contains(SettingsDirectory.TIMER);
        assert has(d,"stopwatch",SettingsDirectory.TIMER,"Study timer");
        assert has(d,"keep running",SettingsDirectory.TIMER,"Study timer");
        assert SettingsDirectory.TITLES[SettingsDirectory.ATMOSPHERE].equals("Atmosphere");
        assert has(d,"appearance",1,"Atmosphere")&&has(d,"show wings",1,"Atmosphere");
        assert has(d,"follow between tabs",1,"Atmosphere")&&has(d,"catch up",1,"Atmosphere");
        assert SettingsDirectory.parent(SettingsDirectory.PANEL)==SettingsDirectory.TRANSLATION;
        assert SettingsDirectory.parent(SettingsDirectory.ACTIONS)==SettingsDirectory.TRANSLATION;
        assert has(d," VoIcE ",3,"Choose voice");
        assert has(d,"Gemini",4,"Gemini on tap")&&has(d,"API keys",4,"Translation accounts & keys");
        assert has(d,"spacing",2,"Word spacing")&&has(d,"line spacing",2,"Reader appearance");
        assert d.find("App theme").isEmpty();
        assert has(d,"fireflies",1,"Atmosphere")&&has(d,"stillness",1,"Atmosphere");
        assert has(d,"galaxy",1,"Atmosphere")&&has(d,"stars",1,"Atmosphere");
        assert has(d,"classic green",1,"Atmosphere")&&has(d,"while reading",1,"Atmosphere");
        assert has(d,"walkthrough",7,"Interactive tutorial")&&has(d,"tutorial",7,"Interactive tutorial");
        assert has(d,"backup",11,"Create backup")&&has(d,"restore",11,"Import backup");
        assert d.find("backup").size()==2;
        assert has(d,"text-encoding",11,"Text encoding");
        assert has(d,"GOOGLE sheets",10,"Dictionary sync");
        assert has(d,"background",10,"Scheduled AI research")&&has(d,"tinkerer",10,"Scheduled AI research");
        assert d.find(" ... ").isEmpty()&&d.find("unrelated-query").isEmpty();
        assert has(d,"word action",4,"Word action")&&d.find("token").isEmpty();
        SettingsDirectory si=new SettingsDirectory(SettingsText::thai,"si",true,true,true);
        assert has(si,"ตั้งเวลา",10,"Scheduled AI research");
        assert has(si,"บทแนะนำ",7,"Interactive tutorial");
        assert has(si,"หิ่งห้อย",1,"Atmosphere")&&has(si,"บรรยากาศ",1,"Atmosphere");
        assert has(si,"กาแล็กซี",1,"Atmosphere");
        assert has(d,"starlight",1,"Atmosphere")&&has(si,"แสงดาว",1,"Atmosphere");
        assert SettingsText.thai("Starlight").equals("แสงดาว");
        assert has(d,"Moonlight",1,"Atmosphere")&&has(si,"แสงจันทร์",1,"Atmosphere");
        assert has(d,"breeze",1,"Atmosphere")&&has(d,"follow lunar phases",1,"Atmosphere");
        assert SettingsText.thai("Moonlight").equals("แสงจันทร์");
        assert has(d,"the old library",1,"Atmosphere")&&has(d,"lamplight",1,"Atmosphere");
        assert has(d,"dust intensity",1,"Atmosphere")&&has(si,"ห้องสมุดเก่า",1,"Atmosphere");
        assert has(d,"match text to atmosphere",1,"Atmosphere")&&has(si,"ปรับสีข้อความตามบรรยากาศ",1,"Atmosphere");
        assert has(d,"lamp brightness",1,"Atmosphere")&&has(si,"ตะเกียงน้ำมัน",1,"Atmosphere");
        assert SettingsText.thai("Dust intensity").equals("ปริมาณละอองฝุ่น");
        assert has(d,"show in open books",1,"Atmosphere")&&has(d,"use library intensity in read",1,"Atmosphere");
        assert has(si,"แสดงเมื่อเปิดหนังสือ",1,"Atmosphere");
        assert has(si,"แสดงปีก",1,"Atmosphere")&&has(si,"บินตามเมื่อเปลี่ยนแท็บ",1,"Atmosphere");
        assert has(d,"twinkle",1,"Atmosphere")&&has(d,"keep library intensity",1,"Atmosphere");
        assert has(si,"ระยิบระยับ",1,"Atmosphere");
        assert SettingsText.thai("Twinkle intensity").equals("ความระยิบระยับ");
        assert has(si,"เลือกเสียง",3,"Choose voice")&&has(si,"voice",3,"Choose voice");
        assert has(si,"token",7,"Remove old update token");
        assert has(si,"gemini",4,"Set up Gemini")&&!has(si,"word action",4,"Word action");
        assert has(si,"alphabet",9,"Letter order")&&!has(si,"spacing",2,"Word spacing");
        assert !has(si,"tone flow",3,"Tone Flow speed");
        assert has(new SettingsDirectory(s->s,"pi",true,false,false),"alphabet",9,"Script");
        assert new SettingsDirectory(s->s,"fr",false,false,false).find("alphabet").isEmpty();
    }
}
