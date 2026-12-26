package org.lingua.reader;

final class VoiceStyle {
    static final String ENGINE="com.reecedunn.espeak";
    static final String MALE="espeak:male",FEMALE="espeak:female";
    static String label(String name){
        for(String token:name.toLowerCase(java.util.Locale.ROOT).split("[^a-z]+")){
            if(token.equals("female"))return "Female";
            if(token.equals("male"))return "Male";
        }
        return "Voice";
    }
    static boolean variant(String id){return MALE.equals(id)||FEMALE.equals(id);}
    static float correction(float requested,int reference,int actual){
        if(reference<=0||actual<=0||requested>=1f)return 1f;
        float rate=requested*actual/reference;
        return rate>=.93f?1f:Math.max(requested,rate);
    }
    static String speech(String style,String plain){
        if(!variant(style))return plain;
        String safe=plain.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
        return "<speak><voice gender=\""+(FEMALE.equals(style)?"female":"male")+"\">"+safe+"</voice></speak>";
    }
}
