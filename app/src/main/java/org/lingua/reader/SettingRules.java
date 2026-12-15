package org.lingua.reader;

final class SettingRules {
    private SettingRules(){}
    static boolean mirror(String server,String region){
        return "jsDelivr".equals(server)||("Auto".equals(server)&&"Asia".equals(region));
    }
    static boolean resettable(String key){
        switch(key){
            case "parallel":case "size":case "theme":case "lookup:target":case "dict:default":
            case "thai:roman":case "thai:wordSpacing":case "thai:readingLine":case "thai:compounds":
            case "audio:speed":case "audio:pause":case "audio:mode":case "audio:repeat":return true;
            default:return key.startsWith("settings:")||key.startsWith("reader:")||
                key.startsWith("typography:")||key.startsWith("prefetch:");
        }
    }
}
