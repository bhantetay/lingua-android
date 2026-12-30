package org.lingua.reader;
import java.util.*;

public class SettingRulesTest {
    public static void main(String[] args){
        for(String key:new String[]{"profile:OpenAI:key","word:key","ai:freeOnly","update:token","vocab","page:b",
                "paragraph:b","audio:position:b","audio:part:b","studio:custom","learned:th:จะ","last","recommendations",
                "thai:corrections","diagnostic:last"})assert !SettingRules.resettable(key):key;
        for(String key:new String[]{"settings:engine","settings:enabled:Translation","reader:gloss","prefetch:limit",
                "reader:dark:paper","audio:pause","theme","parallel"})assert SettingRules.resettable(key):key;
        for(String prefix:new String[]{"","study:si:en:","study:pi:en:","study:th:de:","study:zh-Hant:en-US:"}){
            for(String option:new String[]{"settings:speakTarget","settings:speakText","settings:speakTap","settings:order",
                    "settings:reviewLimit","audio:speed","audio:flowSpeed","audio:pronunciation","practiceStyle","exampleRoman"})
                assert SettingRules.resettable(prefix+option):prefix+option;
            for(String keep:new String[]{"researchWorkbook","batchHistory","researchUndo","researchPrompt0","audio:position:b","ai:freeOnly"})
                assert !SettingRules.resettable(prefix+keep):prefix+keep;
        }
        assert SettingRules.mirror("Auto","Asia");
        assert !SettingRules.mirror("Auto","Other");
        assert !SettingRules.mirror("GitHub","Asia");
        assert SettingRules.mirror("jsDelivr","Europe");
        assert SettingsText.thai("Settings").equals("การตั้งค่า");
        assert SettingsText.thai("OpenAI").equals("OpenAI");
        String original="ภาษาไทย จะ😀";
        List<int[]> words=Arrays.asList(new int[]{0,4},new int[]{4,7},new int[]{8,10});
        Map<Integer,String> glosses=new HashMap<>();glosses.put(4," (language)");glosses.put(10," (will)");
        for(String mode:Arrays.asList("Natural","Subtle","Spaced")){
            WordSpacing map=new WordSpacing(original,words,mode,glosses);
            for(int i=0;i<=original.length();i++){
                assert map.source(map.start(i))==i;
                assert map.source(map.end(i))==i;
                for(int j=map.end(i);j<map.start(i);j++)assert map.source(j)==i;
            }
            for(int[] r:words)assert map.text.substring(map.start(r[0]),map.end(r[1])).equals(original.substring(r[0],r[1]));
            assert map.tap(map.end(4)+2)==3;assert map.tap(map.start(4))==4;
            assert map.text.endsWith("ไทย จะ (will)😀");
        }
        System.out.println("Reset exclusions, public mirrors, Thai labels and annotated offsets passed");
    }
}
