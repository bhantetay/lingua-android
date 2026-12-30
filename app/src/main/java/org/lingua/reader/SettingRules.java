package org.lingua.reader;

final class SettingRules {
    private SettingRules(){}
    static boolean mirror(String server,String region){
        return "jsDelivr".equals(server)||("Auto".equals(server)&&"Asia".equals(region));
    }
    static boolean resettable(String key){
        // Thai → English predates study profiles and uses the unprefixed names.
        if(key.startsWith("study:")){
            int target=key.indexOf(':',6);
            int end=target<0?-1:key.indexOf(':',target+1);
            return end>0&&pairSetting(key.substring(end+1));
        }
        if(pairSetting(key))return true;
        switch(key){
            case "parallel":case "size":case "theme":case "lookup:target":case "dict:default":
            case "thai:roman":case "thai:wordSpacing":case "thai:readingLine":case "thai:compounds":
            case "audio:natural":case "audio:flow":case "audio:pause":case "audio:mode":case "audio:repeat":return true;
            default:return key.startsWith("settings:")||key.startsWith("reader:")||
                key.startsWith("typography:")||key.startsWith("prefetch:");
        }
    }
    private static boolean pairSetting(String key){
        switch(key){
            case "audio:speed":case "audio:flowSpeed":case "audio:pronunciation":
            case "settings:speakText":case "settings:speakTarget":case "settings:speakTap":
            case "settings:reviewLimit":case "settings:order":case "practiceStyle":case "exampleRoman":return true;
            default:return false;
        }
    }
}
