package org.lingua.reader;

final class VoiceStyle {
    static final String ENGINE="com.reecedunn.espeak";
    static final String MALE="espeak:male",FEMALE="espeak:female";
    static boolean variant(String id){return MALE.equals(id)||FEMALE.equals(id);}
    static String speech(String style,String plain){
        if(!variant(style))return plain;
        String safe=plain.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
        return "<speak><voice gender=\""+(FEMALE.equals(style)?"female":"male")+"\">"+safe+"</voice></speak>";
    }
}
